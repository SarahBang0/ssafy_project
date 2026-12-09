package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.ai.client.AiCallException;
import com.ssafy.bidalarm.ai.client.AiChangeNote;
import com.ssafy.bidalarm.ai.client.AiClient;
import com.ssafy.bidalarm.ai.client.AiErrorCode;
import com.ssafy.bidalarm.bid.domain.BidChange;
import com.ssafy.bidalarm.bid.domain.BidChangeNoteInput;
import com.ssafy.bidalarm.bid.domain.BidChangeStep;
import com.ssafy.bidalarm.bid.domain.BidChangeType;
import com.ssafy.bidalarm.bid.mapper.BidChangeMapper;
import com.ssafy.bidalarm.bid.mapper.BidChangeNoteMapper;
import com.ssafy.bidalarm.bid.mapper.BidChangeReadMapper;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-AI-06.3 케이스 1~7. 가짜 AiClient + 진짜 06.2 입력 만들기 + 실제 H2 매퍼 + 고정 시계(KST 2026-12-09 10:00). */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BidChangeNoteServiceTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 10, 0);
  private static final String NO = "R26BK00000001";
  private static final String ORD = "001";
  private static final String OLD_NOTE = "먼저 저장된 해설";

  @Autowired BidChangeNoteMapper noteMapper;
  @Autowired BidChangeMapper changeMapper;
  @Autowired BidChangeReadMapper readMapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;
  AiClient aiClient;
  BidChangeNoteInputBuilder inputBuilder = new BidChangeNoteInputBuilder();
  BidChangeNoteService service;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM bid_change_note");
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    aiClient = mock(AiClient.class);
    Clock clock = Clock.fixed(NOW.atZone(KST).toInstant(), KST);
    service =
        new BidChangeNoteService(
            noteMapper, changeMapper, readMapper, inputBuilder, aiClient, clock);
  }

  private void insertOrds() {
    jdbc.update("INSERT INTO bid (bid_no) VALUES (?)", NO);
    insertNotice("000", "2026-12-01 09:00:00");
    insertNotice("001", "2026-12-03 09:00:00");
  }

  private void insertNotice(String ord, String registeredAt) {
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, registered_at, raw_json,"
            + " collected_at) VALUES (?, ?, 'ACTIVE', '제목', ?, '{}', '2026-12-05 10:00:00')",
        NO,
        ord,
        registeredAt);
  }

  private void insertChange(String type, String oldValue, String newValue) {
    jdbc.update(
        "INSERT INTO bid_change (bid_no, bid_ord, prev_bid_ord, change_type, old_value, new_value,"
            + " changed_at) VALUES (?, '001', '000', ?, ?, ?, '2026-12-03 09:00:00')",
        NO,
        type,
        oldValue,
        newValue);
  }

  private void insertChanges() {
    insertChange("CLOSE_AT", "2026-12-10T18:00:00", "2026-12-12T18:00:00");
    insertChange("ATTACHMENT_ADDED", null, "과업지시서.hwp");
  }

  private void aiReturns(String text) {
    when(aiClient.changeNote(anyString(), anyString(), any())).thenReturn(new AiChangeNote(text));
  }

  private int rowCount() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM bid_change_note", Integer.class);
  }

  private void insertNote(String text) {
    jdbc.update(
        "INSERT INTO bid_change_note (bid_no, bid_ord, note_text, made_at) VALUES (?, ?, ?, ?)",
        NO,
        ORD,
        text,
        LocalDateTime.of(2026, 12, 5, 9, 0));
  }

  private String savedText() {
    return jdbc.queryForObject("SELECT note_text FROM bid_change_note", String.class);
  }

  private Throwable[] thrown() {
    return new Throwable[1];
  }

  // 1
  @Test
  void 해설이_없는_차수는_AI가_준_글을_공백을_잘라_저장한다() {
    // Given
    insertOrds();
    insertChanges();
    aiReturns("  해설  ");

    // When
    BidChangeNoteResult result = service.make(NO, ORD);

    // Then
    assertThat(result).isEqualTo(BidChangeNoteResult.SAVED);
    assertThat(rowCount()).isEqualTo(1);
    assertThat(jdbc.queryForObject("SELECT bid_ord FROM bid_change_note", String.class))
        .isEqualTo("001");
    assertThat(savedText()).isEqualTo("해설");
    assertThat(
            jdbc.queryForObject("SELECT made_at FROM bid_change_note", Timestamp.class)
                .toLocalDateTime())
        .isEqualTo(NOW);
  }

  // 1
  @Test
  void AI에_넘기는_facts와_addedFiles는_06_2_입력과_같다() {
    // Given
    insertOrds();
    insertChanges();
    aiReturns("해설");
    BidChangeNoteInput expected =
        inputBuilder
            .build(
                new BidChangeStep(
                    "001",
                    "000",
                    LocalDateTime.of(2026, 12, 3, 9, 0),
                    List.of(
                        new BidChange(
                            BidChangeType.CLOSE_AT, "2026-12-10T18:00:00", "2026-12-12T18:00:00"),
                        new BidChange(BidChangeType.ATTACHMENT_ADDED, null, "과업지시서.hwp"))))
            .orElseThrow();

    // When
    service.make(NO, ORD);

    // Then
    ArgumentCaptor<BidChangeNoteInput> sent = ArgumentCaptor.forClass(BidChangeNoteInput.class);
    verify(aiClient).changeNote(eq(NO), eq(ORD), sent.capture());
    assertThat(sent.getValue().facts()).isEqualTo(expected.facts());
    assertThat(sent.getValue().addedFiles()).isEqualTo(expected.addedFiles());
    assertThat(sent.getValue().addedFiles()).containsExactly("과업지시서.hwp");
  }

  // 2
  @Test
  void 이미_해설이_있으면_AI를_부르지_않고_이미_있음이다() {
    // Given
    insertOrds();
    insertChanges();
    insertNote(OLD_NOTE);

    // When
    BidChangeNoteResult result = service.make(NO, ORD);

    // Then
    assertThat(result).isEqualTo(BidChangeNoteResult.EXISTS);
    verify(aiClient, never()).changeNote(anyString(), anyString(), any());
    assertThat(rowCount()).isEqualTo(1);
    assertThat(savedText()).isEqualTo(OLD_NOTE);
  }

  // 3
  @ParameterizedTest(name = "{0}")
  @CsvSource({"그 차수의 변경 행 없음,001,false", "첫 차수 000,000,true"})
  void 변경_행이_없거나_첫_차수면_AI를_부르지_않고_저장하지_않는다(String 이름, String ord, boolean withChanges) {
    // Given
    insertOrds();
    if (withChanges) {
      insertChanges();
    }

    // When
    BidChangeNoteResult result = service.make(NO, ord);

    // Then
    assertThat(result).isEqualTo(BidChangeNoteResult.NOT_TARGET);
    verify(aiClient, never()).changeNote(anyString(), anyString(), any());
    assertThat(rowCount()).isZero();
  }

  // 4
  @ParameterizedTest
  @EnumSource(AiErrorCode.class)
  void AI_호출이_실패하면_저장하지_않고_실패를_돌려준다(AiErrorCode code) {
    // Given
    insertOrds();
    insertChanges();
    when(aiClient.changeNote(anyString(), anyString(), any())).thenThrow(new AiCallException(code));

    // When
    Throwable[] thrown = thrown();
    BidChangeNoteResult result = null;
    try {
      result = service.make(NO, ORD);
    } catch (Throwable t) {
      thrown[0] = t;
    }

    // Then
    assertThat(thrown[0]).isNull();
    assertThat(result).isEqualTo(BidChangeNoteResult.FAILED);
    assertThat(rowCount()).isZero();
  }

  // 5
  @Test
  void AI_호출이_뜻밖의_예외를_던져도_밖으로_안_나가고_실패다() {
    // Given
    insertOrds();
    insertChanges();
    when(aiClient.changeNote(anyString(), anyString(), any()))
        .thenThrow(new IllegalStateException("boom"));

    // When
    Throwable[] thrown = thrown();
    BidChangeNoteResult result = null;
    try {
      result = service.make(NO, ORD);
    } catch (Throwable t) {
      thrown[0] = t;
    }

    // Then
    assertThat(thrown[0]).isNull();
    assertThat(result).isEqualTo(BidChangeNoteResult.FAILED);
    assertThat(rowCount()).isZero();
  }

  // 6
  @ParameterizedTest
  @ValueSource(strings = {"", "   "})
  void 응답_글이_비었거나_공백뿐이면_저장하지_않고_실패다(String text) {
    // Given
    insertOrds();
    insertChanges();
    aiReturns(text);

    // When
    BidChangeNoteResult result = service.make(NO, ORD);

    // Then
    assertThat(result).isEqualTo(BidChangeNoteResult.FAILED);
    assertThat(rowCount()).isZero();
  }

  // 7
  @Test
  void AI를_부르는_사이_같은_행이_먼저_저장되면_이미_있음이고_먼저_저장된_글이_남는다() {
    // Given
    insertOrds();
    insertChanges();
    when(aiClient.changeNote(anyString(), anyString(), any()))
        .thenAnswer(
            inv -> {
              insertNote(OLD_NOTE);
              return new AiChangeNote("새 해설");
            });

    // When
    Throwable[] thrown = thrown();
    BidChangeNoteResult result = null;
    try {
      result = service.make(NO, ORD);
    } catch (Throwable t) {
      thrown[0] = t;
    }

    // Then
    assertThat(thrown[0]).isNull();
    assertThat(result).isEqualTo(BidChangeNoteResult.EXISTS);
    assertThat(rowCount()).isEqualTo(1);
    assertThat(savedText()).isEqualTo(OLD_NOTE);
  }
}
