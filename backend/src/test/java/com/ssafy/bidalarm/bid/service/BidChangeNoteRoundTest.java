package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.ai.client.AiCallException;
import com.ssafy.bidalarm.ai.client.AiChangeNote;
import com.ssafy.bidalarm.ai.client.AiClient;
import com.ssafy.bidalarm.ai.client.AiErrorCode;
import com.ssafy.bidalarm.bid.mapper.BidChangeMapper;
import com.ssafy.bidalarm.bid.mapper.BidChangeNoteMapper;
import com.ssafy.bidalarm.bid.mapper.BidChangeReadMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * FR-AI-06.4 케이스 4~7. 진짜 매퍼·H2, 진짜 BidChangeNoteService(가짜 AiClient), 옮길 수 있는 시계(2026-12-10 12:00
 * KST에서 시작). 「대상 아님」은 후보(변경 행이 있는 차수)에서는 진짜 서비스가 만들 수 없어 서비스를 Mockito spy로 두고 그 공고만 NOT_TARGET을
 * 돌려준다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BidChangeNoteRoundTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final LocalDateTime START = LocalDateTime.of(2026, 12, 10, 12, 0);
  private static final LocalDateTime CLOSE = LocalDateTime.of(2026, 12, 20, 18, 0);
  private static final String PREFIX = "RR64";

  /** 시간을 옮길 수 있는 시계. */
  static class MovableClock extends Clock {
    private Instant now;

    MovableClock(LocalDateTime start) {
      this.now = start.atZone(KST).toInstant();
    }

    void advance(Duration d) {
      now = now.plus(d);
    }

    @Override
    public ZoneId getZone() {
      return KST;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return now;
    }
  }

  @Autowired BidChangeNoteMapper mapper;
  @Autowired BidChangeMapper changeMapper;
  @Autowired BidChangeReadMapper readMapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;
  AiClient aiClient;
  BidChangeNoteService service;
  MovableClock clock;
  BidChangeNoteRound round;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM bid_change_note");
    // 다른 테스트가 남긴 공고가 후보에 섞이지 않게 뺀다 (테스트 트랜잭션 안이라 끝나면 롤백)
    jdbc.update("UPDATE bid_notice SET status = 'CANCELED' WHERE bid_no NOT LIKE 'RR64%'");
    aiClient = mock(AiClient.class);
    clock = new MovableClock(START);
    when(aiClient.changeNote(anyString(), anyString(), any())).thenReturn(new AiChangeNote("해설"));
    service =
        spy(
            new BidChangeNoteService(
                mapper,
                changeMapper,
                readMapper,
                new BidChangeNoteInputBuilder(),
                aiClient,
                clock));
    round = new BidChangeNoteRound(mapper, service, clock, 5);
  }

  /** 번호 n이 클수록 001 등록 시각이 오래된 공고(번호 1이 가장 최신). 000 + 변경 행이 있는 001. */
  private String bid(String tag, int n) {
    String bidNo = PREFIX + tag + n;
    jdbc.update("INSERT INTO bid (bid_no) VALUES (?)", bidNo);
    insertNotice(bidNo, "000", LocalDateTime.of(2026, 12, 1, 9, 0));
    insertNotice(bidNo, "001", LocalDateTime.of(2026, 12, 10, 11, 59).minusMinutes(n));
    jdbc.update(
        "INSERT INTO bid_change (bid_no, bid_ord, prev_bid_ord, change_type, old_value, new_value,"
            + " changed_at) VALUES (?, '001', '000', 'TITLE', '앞', '뒤', '2026-12-09 09:00:00')",
        bidNo);
    return bidNo;
  }

  private void insertNotice(String bidNo, String ord, LocalDateTime registeredAt) {
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, registered_at, close_at, raw_json,"
            + " collected_at) VALUES (?, ?, 'ACTIVE', '제목', ?, ?, '{}', '2026-12-09 09:00:00')",
        bidNo,
        ord,
        registeredAt,
        CLOSE);
  }

  private List<String> savedBidNos() {
    return jdbc.queryForList(
        "SELECT bid_no FROM bid_change_note WHERE bid_no LIKE '" + PREFIX + "%' ORDER BY bid_no",
        String.class);
  }

  private List<String> aiCalledBidNos(int times) {
    ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
    verify(aiClient, times(times)).changeNote(captor.capture(), anyString(), any());
    return captor.getAllValues();
  }

  private void makeCalls(String bidNo, int times) {
    verify(service, times(times)).make(eq(bidNo), anyString());
  }

  private void notTarget(String bidNo) {
    doReturn(BidChangeNoteResult.NOT_TARGET).when(service).make(eq(bidNo), anyString());
  }

  private void aiFails(String bidNo) {
    when(aiClient.changeNote(eq(bidNo), anyString(), any()))
        .thenThrow(new AiCallException(AiErrorCode.AI_UNAVAILABLE));
  }

  // 4
  @Test
  void 첫_회차에는_최신_후보_5건만_AI로_만들어_저장한다() {
    // Given
    for (int n = 1; n <= 7; n++) {
      bid("D", n);
    }

    // When
    round.runOnce();

    // Then
    assertThat(aiCalledBidNos(5)).containsExactly("RR64D1", "RR64D2", "RR64D3", "RR64D4", "RR64D5");
    assertThat(savedBidNos()).containsExactly("RR64D1", "RR64D2", "RR64D3", "RR64D4", "RR64D5");
  }

  // 4
  @Test
  void 둘째_회차에는_남은_2건을_만든다() {
    // Given
    for (int n = 1; n <= 7; n++) {
      bid("D", n);
    }
    round.runOnce();

    // When
    round.runOnce();

    // Then
    assertThat(aiCalledBidNos(7)).endsWith("RR64D6", "RR64D7");
    assertThat(savedBidNos()).hasSize(7);
  }

  // 5
  @Test
  void 대상_아님_2건은_AI_호출로_세지_않고_뒤의_정상_후보_5건을_만든다() {
    // Given: 가장 최신 2건이 대상 아님, 그 뒤 정상 6건
    for (int n = 1; n <= 8; n++) {
      bid("E", n);
    }
    notTarget("RR64E1");
    notTarget("RR64E2");

    // When
    round.runOnce();

    // Then
    assertThat(aiCalledBidNos(5)).containsExactly("RR64E3", "RR64E4", "RR64E5", "RR64E6", "RR64E7");
    assertThat(savedBidNos()).containsExactly("RR64E3", "RR64E4", "RR64E5", "RR64E6", "RR64E7");
  }

  // 6
  @Test
  void 실패한_후보는_2시간_안에는_건너뛰고_2시간이_되면_다시_본다() {
    // Given
    String bidNo = bid("F", 1);
    aiFails(bidNo);
    round.runOnce();
    makeCalls(bidNo, 1);

    // When / Then: 1시간 59분 뒤에는 건너뜀
    clock.advance(Duration.ofMinutes(119));
    round.runOnce();
    makeCalls(bidNo, 1);

    // When / Then: 첫 실패에서 2시간이 되면 다시 봄
    clock.advance(Duration.ofMinutes(1));
    round.runOnce();
    makeCalls(bidNo, 2);
  }

  // 6
  @Test
  void 대상_아님_후보는_하루_뒤에도_건너뛴다() {
    // Given
    String bidNo = bid("H", 1);
    notTarget(bidNo);
    round.runOnce();
    makeCalls(bidNo, 1);

    // When
    clock.advance(Duration.ofDays(1));
    round.runOnce();

    // Then
    makeCalls(bidNo, 1);
  }

  // 7
  @Test
  void AI_서버가_꺼져_있어도_첫_회차는_AI를_5번만_부르고_끝난다() {
    // Given
    for (int n = 1; n <= 8; n++) {
      bid("I", n);
    }
    when(aiClient.changeNote(anyString(), anyString(), any()))
        .thenThrow(new AiCallException(AiErrorCode.AI_UNAVAILABLE));

    // When
    round.runOnce();

    // Then
    assertThat(aiCalledBidNos(5)).doesNotHaveDuplicates();
    assertThat(savedBidNos()).isEmpty();
  }

  // 7
  @Test
  void AI_서버가_꺼져_있으면_둘째_회차는_첫_회차에_실패한_건을_빼고_남은_3건만_부른다() {
    // Given
    for (int n = 1; n <= 8; n++) {
      bid("I", n);
    }
    when(aiClient.changeNote(anyString(), anyString(), any()))
        .thenThrow(new AiCallException(AiErrorCode.AI_UNAVAILABLE));
    round.runOnce();

    // When
    round.runOnce();

    // Then
    List<String> called = aiCalledBidNos(8);
    assertThat(called).doesNotHaveDuplicates();
    assertThat(Set.copyOf(called))
        .containsExactlyInAnyOrder(
            "RR64I1", "RR64I2", "RR64I3", "RR64I4", "RR64I5", "RR64I6", "RR64I7", "RR64I8");
  }

  // 4 (#1184 리뷰 참고 2): 건너뛴 후보가 한 쪽(50건)을 넘어도 다음 쪽을 이어 읽는다
  @Test
  void 앞_51건이_대상_아님이면_2쪽까지_읽어_그_뒤_정상_후보_5건을_만든다() {
    // Given: 가장 최신 51건이 대상 아님, 그 뒤 정상 5건 (모두 56건)
    for (int n = 1; n <= 56; n++) {
      bid("P", n);
    }
    for (int n = 1; n <= 51; n++) {
      notTarget("RR64P" + n);
    }

    // When
    round.runOnce();

    // Then
    assertThat(aiCalledBidNos(5))
        .containsExactly("RR64P52", "RR64P53", "RR64P54", "RR64P55", "RR64P56");
    makeCalls("RR64P1", 1);
    makeCalls("RR64P51", 1);
  }
}
