package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.ai.client.AiCallException;
import com.ssafy.bidalarm.ai.client.AiClient;
import com.ssafy.bidalarm.ai.client.AiErrorCode;
import com.ssafy.bidalarm.ai.client.AiSummary;
import com.ssafy.bidalarm.bid.domain.BidLimits;
import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidSummaryInput;
import com.ssafy.bidalarm.bid.domain.BidSummaryInputStatus;
import com.ssafy.bidalarm.bid.domain.LimitState;
import com.ssafy.bidalarm.bid.mapper.BidSummaryMapper;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * FR-AI-02.3 케이스 1~8. 가짜 AiClient·BidLimitReader + 진짜 02.2 입력 만들기 + 실제 H2 매퍼 + 고정 시계(KST 2026-12-08
 * 10:00).
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BidSummaryServiceTest {

  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 8, 10, 0);
  private static final LocalDateTime REGISTERED = LocalDateTime.of(2026, 12, 1, 9, 0);
  private static final String NO = "R26BK00000001";
  private static final String ORD = "000";
  private static final String OLD_LINES = "[\"먼저 저장된 줄\",\"둘째\",\"셋째\"]";

  @Autowired BidSummaryMapper mapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;
  AiClient aiClient;
  BidLimitReader limitReader;
  BidSummaryInputBuilder inputBuilder = new BidSummaryInputBuilder();
  BidSummaryService service;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM bid_summary");
    aiClient = mock(AiClient.class);
    limitReader = mock(BidLimitReader.class);
    Clock clock = Clock.fixed(NOW.atZone(KST).toInstant(), KST);
    service = new BidSummaryService(mapper, inputBuilder, limitReader, aiClient, clock);
  }

  private static BidNotice notice(boolean withContent) {
    BidNotice n = new BidNotice();
    ReflectionTestUtils.setField(n, "bidNo", NO);
    ReflectionTestUtils.setField(n, "bidOrd", ORD);
    ReflectionTestUtils.setField(n, "registeredAt", REGISTERED);
    if (withContent) {
      ReflectionTestUtils.setField(n, "estimatedPrice", 120_000_000L);
      ReflectionTestUtils.setField(n, "awardMethodName", "적격심사제");
      ReflectionTestUtils.setField(n, "noticedAt", LocalDateTime.of(2026, 12, 1, 0, 0));
      ReflectionTestUtils.setField(n, "closeAt", LocalDateTime.of(2026, 12, 10, 18, 0));
      ReflectionTestUtils.setField(n, "openAt", LocalDateTime.of(2026, 12, 11, 11, 0));
    }
    return n;
  }

  private static BidLimits noLimits() {
    return new BidLimits(LimitState.NONE, List.of(), LimitState.NONE, List.of());
  }

  private static BidLimits notCollected() {
    return new BidLimits(LimitState.NOT_COLLECTED, List.of(), LimitState.NOT_COLLECTED, List.of());
  }

  private void limits(BidLimits limits) {
    when(limitReader.read(NO, ORD, REGISTERED)).thenReturn(limits);
  }

  private void aiReturns(String... lines) {
    when(aiClient.summary(anyString(), anyString(), any()))
        .thenReturn(new AiSummary(List.of(lines)));
  }

  private int rowCount() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM bid_summary", Integer.class);
  }

  private void insertRow(String linesJson) {
    jdbc.update(
        "INSERT INTO bid_summary (bid_no, bid_ord, lines_json, made_at) VALUES (?, ?, ?, ?)",
        NO,
        ORD,
        linesJson,
        LocalDateTime.of(2026, 12, 5, 9, 0));
  }

  private String savedLines() {
    return jdbc.queryForObject("SELECT lines_json FROM bid_summary", String.class);
  }

  // 1
  @Test
  void 요약이_없는_공고는_AI가_준_세_줄을_공백을_잘라_저장한다() throws Exception {
    // Given
    limits(noLimits());
    aiReturns("  첫째 줄 ", "둘째 줄", "셋째 줄  ");

    // When
    BidSummaryResult result = service.make(notice(true));

    // Then
    assertThat(result).isEqualTo(BidSummaryResult.SAVED);
    assertThat(rowCount()).isEqualTo(1);
    assertThat(jdbc.queryForObject("SELECT bid_ord FROM bid_summary", String.class))
        .isEqualTo("000");
    List<String> saved = MAPPER.readValue(savedLines(), new TypeReference<>() {});
    assertThat(saved).containsExactly("첫째 줄", "둘째 줄", "셋째 줄");
    assertThat(
            jdbc.queryForObject("SELECT made_at FROM bid_summary", Timestamp.class)
                .toLocalDateTime())
        .isEqualTo(NOW);
  }

  // 1
  @Test
  void AI에_넘기는_여섯_칸은_02_2_입력과_같다() {
    // Given
    BidNotice notice = notice(true);
    limits(noLimits());
    aiReturns("가", "나", "다");
    BidSummaryInput expected = inputBuilder.build(notice, noLimits());

    // When
    service.make(notice);

    // Then
    ArgumentCaptor<BidSummaryInput> sent = ArgumentCaptor.forClass(BidSummaryInput.class);
    verify(aiClient)
        .summary(
            org.mockito.ArgumentMatchers.eq(NO),
            org.mockito.ArgumentMatchers.eq(ORD),
            sent.capture());
    assertThat(expected.status()).isEqualTo(BidSummaryInputStatus.READY);
    assertThat(sent.getValue()).isEqualTo(expected);
  }

  // 2
  @Test
  void 이미_요약이_있으면_AI를_부르지_않고_이미_있음이다() {
    // Given
    limits(noLimits());
    insertRow(OLD_LINES);

    // When
    BidSummaryResult result = service.make(notice(true));

    // Then
    assertThat(result).isEqualTo(BidSummaryResult.EXISTS);
    verify(aiClient, never()).summary(anyString(), anyString(), any());
    assertThat(rowCount()).isEqualTo(1);
    assertThat(savedLines()).isEqualTo(OLD_LINES);
  }

  // 3
  @Test
  void 요약_입력이_대상_아님이면_AI를_부르지_않고_저장하지_않는다() {
    // Given
    limits(noLimits());

    // When
    BidSummaryResult result = service.make(notice(false));

    // Then
    assertThat(result).isEqualTo(BidSummaryResult.NOT_TARGET);
    verify(aiClient, never()).summary(anyString(), anyString(), any());
    assertThat(rowCount()).isZero();
  }

  // 4
  @Test
  void 제한_정보를_아직_못_받았으면_이번엔_안_만든다() {
    // Given
    limits(notCollected());

    // When
    BidSummaryResult result = service.make(notice(true));

    // Then
    assertThat(result).isEqualTo(BidSummaryResult.NOT_YET);
    verify(aiClient, never()).summary(anyString(), anyString(), any());
    assertThat(rowCount()).isZero();
  }

  // 5
  @ParameterizedTest
  @EnumSource(AiErrorCode.class)
  void AI_호출이_실패하면_저장하지_않고_실패를_돌려준다(AiErrorCode code) {
    // Given
    limits(noLimits());
    when(aiClient.summary(anyString(), anyString(), any())).thenThrow(new AiCallException(code));

    // When
    Throwable[] thrown = new Throwable[1];
    BidSummaryResult result = null;
    try {
      result = service.make(notice(true));
    } catch (Throwable t) {
      thrown[0] = t;
    }

    // Then
    assertThat(thrown[0]).isNull();
    assertThat(result).isEqualTo(BidSummaryResult.FAILED);
    assertThat(rowCount()).isZero();
  }

  // 6
  @Test
  void AI_호출이_뜻밖의_예외를_던져도_밖으로_안_나가고_실패다() {
    // Given
    limits(noLimits());
    when(aiClient.summary(anyString(), anyString(), any()))
        .thenThrow(new IllegalStateException("boom"));

    // When
    Throwable[] thrown = new Throwable[1];
    BidSummaryResult result = null;
    try {
      result = service.make(notice(true));
    } catch (Throwable t) {
      thrown[0] = t;
    }

    // Then
    assertThat(thrown[0]).isNull();
    assertThat(result).isEqualTo(BidSummaryResult.FAILED);
    assertThat(rowCount()).isZero();
  }

  static Stream<Arguments> 잘못된_줄들() {
    return Stream.of(
        Arguments.of("줄 2개", List.of("가", "나")),
        Arguments.of("줄 4개", List.of("가", "나", "다", "라")),
        Arguments.of("공백뿐인 줄", List.of("가", "   ", "다")));
  }

  // 7
  @ParameterizedTest(name = "{0}")
  @MethodSource("잘못된_줄들")
  void 응답_줄이_세_개가_아니거나_공백뿐이면_저장하지_않고_실패다(String 이름, List<String> lines) {
    // Given
    limits(noLimits());
    when(aiClient.summary(anyString(), anyString(), any())).thenReturn(new AiSummary(lines));

    // When
    BidSummaryResult result = service.make(notice(true));

    // Then
    assertThat(result).isEqualTo(BidSummaryResult.FAILED);
    assertThat(rowCount()).isZero();
  }

  // 8
  @Test
  void AI를_부르는_사이_같은_행이_먼저_저장되면_이미_있음이고_먼저_저장된_줄이_남는다() {
    // Given
    limits(noLimits());
    when(aiClient.summary(anyString(), anyString(), any()))
        .thenAnswer(
            inv -> {
              insertRow(OLD_LINES);
              return new AiSummary(List.of("새 줄1", "새 줄2", "새 줄3"));
            });

    // When
    Throwable[] thrown = new Throwable[1];
    BidSummaryResult result = null;
    try {
      result = service.make(notice(true));
    } catch (Throwable t) {
      thrown[0] = t;
    }

    // Then
    assertThat(thrown[0]).isNull();
    assertThat(result).isEqualTo(BidSummaryResult.EXISTS);
    assertThat(rowCount()).isEqualTo(1);
    assertThat(savedLines()).isEqualTo(OLD_LINES);
  }
}
