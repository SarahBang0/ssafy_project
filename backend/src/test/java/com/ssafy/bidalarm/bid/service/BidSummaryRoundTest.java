package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.ai.client.AiCallException;
import com.ssafy.bidalarm.ai.client.AiClient;
import com.ssafy.bidalarm.ai.client.AiErrorCode;
import com.ssafy.bidalarm.ai.client.AiSummary;
import com.ssafy.bidalarm.bid.domain.BidLimits;
import com.ssafy.bidalarm.bid.domain.LimitState;
import com.ssafy.bidalarm.bid.mapper.BidSummaryMapper;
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
 * FR-AI-02.4 케이스 4~7. 진짜 매퍼·H2, 진짜 BidSummaryService(가짜 AiClient·BidLimitReader), 옮길 수 있는
 * 시계(2026-12-08 12:00 KST에서 시작).
 *
 * <p>「대상 아님」은 마감·개찰이 있는 후보 공고에서는 02.2 입력 만들기가 만들 수 없어서(일정이 생김) BidSummaryService를 Mockito spy로 두고 그
 * 공고만 NOT_TARGET을 돌려준다. 나머지 결과는 진짜 서비스가 만든다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BidSummaryRoundTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final LocalDateTime START = LocalDateTime.of(2026, 12, 8, 12, 0);
  private static final LocalDateTime CLOSE = LocalDateTime.of(2026, 12, 20, 18, 0);
  private static final String PREFIX = "RR24";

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

  @Autowired BidSummaryMapper mapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;
  AiClient aiClient;
  BidLimitReader limitReader;
  BidSummaryService service;
  MovableClock clock;
  BidSummaryRound round;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM bid_summary");
    // 다른 테스트가 남긴 공고가 후보에 섞이지 않게 뺀다 (테스트 트랜잭션 안이라 끝나면 롤백)
    jdbc.update("UPDATE bid_notice SET status = 'CANCELED' WHERE bid_no NOT LIKE 'RR24%'");
    aiClient = mock(AiClient.class);
    limitReader = mock(BidLimitReader.class);
    clock = new MovableClock(START);
    when(limitReader.read(anyString(), anyString(), any()))
        .thenReturn(new BidLimits(LimitState.NONE, List.of(), LimitState.NONE, List.of()));
    when(aiClient.summary(anyString(), anyString(), any()))
        .thenReturn(new AiSummary(List.of("가", "나", "다")));
    service =
        spy(
            new BidSummaryService(
                mapper, new BidSummaryInputBuilder(), limitReader, aiClient, clock));
    round = new BidSummaryRound(mapper, service, clock, 5);
  }

  /** 번호 n이 클수록 공고일시가 오래된 공고(번호 1이 가장 최신). */
  private String notice(String tag, int n) {
    String bidNo = PREFIX + tag + n;
    jdbc.update(
        "INSERT INTO bid (bid_no) SELECT ? WHERE NOT EXISTS (SELECT 1 FROM bid WHERE bid_no = ?)",
        bidNo,
        bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, estimated_price, noticed_at,"
            + " close_at, raw_json, collected_at) VALUES (?, '000', 'ACTIVE', '제목', 1000000, ?, ?,"
            + " '{}', '2026-12-08 09:00:00')",
        bidNo,
        LocalDateTime.of(2026, 12, 8, 11, 59).minusMinutes(n),
        CLOSE);
    return bidNo;
  }

  private List<String> savedBidNos() {
    return jdbc.queryForList(
        "SELECT bid_no FROM bid_summary WHERE bid_no LIKE '" + PREFIX + "%' ORDER BY bid_no",
        String.class);
  }

  private List<String> aiCalledBidNos(int times) {
    ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
    verify(aiClient, times(times)).summary(captor.capture(), anyString(), any());
    return captor.getAllValues();
  }

  private void makeCalls(String bidNo, int times) {
    verify(service, times(times)).make(argThat(n -> n != null && bidNo.equals(n.getBidNo())));
  }

  private void notTarget(String bidNo) {
    doReturn(BidSummaryResult.NOT_TARGET)
        .when(service)
        .make(argThat(n -> n != null && bidNo.equals(n.getBidNo())));
  }

  private void notYet(String bidNo) {
    when(limitReader.read(eq(bidNo), anyString(), any()))
        .thenReturn(
            new BidLimits(
                LimitState.NOT_COLLECTED, List.of(), LimitState.NOT_COLLECTED, List.of()));
  }

  private void aiFails(String bidNo) {
    when(aiClient.summary(eq(bidNo), anyString(), any()))
        .thenThrow(new AiCallException(AiErrorCode.AI_UNAVAILABLE));
  }

  // 4
  @Test
  void 첫_회차에는_최신_공고_5건만_AI로_만들어_저장한다() {
    // Given
    for (int n = 1; n <= 7; n++) {
      notice("D", n);
    }

    // When
    round.runOnce();

    // Then
    assertThat(aiCalledBidNos(5)).containsExactly("RR24D1", "RR24D2", "RR24D3", "RR24D4", "RR24D5");
    assertThat(savedBidNos()).containsExactly("RR24D1", "RR24D2", "RR24D3", "RR24D4", "RR24D5");
  }

  // 4
  @Test
  void 둘째_회차에는_남은_2건을_만든다() {
    // Given
    for (int n = 1; n <= 7; n++) {
      notice("D", n);
    }
    round.runOnce();

    // When
    round.runOnce();

    // Then
    assertThat(aiCalledBidNos(7)).endsWith("RR24D6", "RR24D7");
    assertThat(savedBidNos()).hasSize(7);
  }

  // 5
  @Test
  void 대상_아님과_이번엔_안_만듦은_AI_호출로_세지_않고_뒤의_정상_공고_5건을_만든다() {
    // Given: 가장 최신 3건이 건너뛰는 공고, 그 뒤 정상 6건
    for (int n = 1; n <= 9; n++) {
      notice("E", n);
    }
    notTarget("RR24E1");
    notTarget("RR24E2");
    notYet("RR24E3");

    // When
    round.runOnce();

    // Then
    assertThat(aiCalledBidNos(5)).containsExactly("RR24E4", "RR24E5", "RR24E6", "RR24E7", "RR24E8");
    assertThat(savedBidNos()).containsExactly("RR24E4", "RR24E5", "RR24E6", "RR24E7", "RR24E8");
  }

  // 6
  @Test
  void 실패한_공고는_2시간_안에는_건너뛰고_2시간이_되면_다시_본다() {
    // Given
    String bidNo = notice("F", 1);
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
  void 이번엔_안_만든_공고는_2시간_안에는_건너뛰고_2시간이_되면_다시_본다() {
    // Given
    String bidNo = notice("G", 1);
    notYet(bidNo);
    round.runOnce();
    makeCalls(bidNo, 1);

    // When / Then
    clock.advance(Duration.ofMinutes(119));
    round.runOnce();
    makeCalls(bidNo, 1);

    clock.advance(Duration.ofMinutes(1));
    round.runOnce();
    makeCalls(bidNo, 2);
  }

  // 6
  @Test
  void 대상_아님_공고는_하루_뒤에도_건너뛴다() {
    // Given
    String bidNo = notice("H", 1);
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
      notice("I", n);
    }
    when(aiClient.summary(anyString(), anyString(), any()))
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
      notice("I", n);
    }
    when(aiClient.summary(anyString(), anyString(), any()))
        .thenThrow(new AiCallException(AiErrorCode.AI_UNAVAILABLE));
    round.runOnce();

    // When
    round.runOnce();

    // Then
    List<String> called = aiCalledBidNos(8);
    assertThat(called).doesNotHaveDuplicates();
    assertThat(Set.copyOf(called))
        .containsExactlyInAnyOrder(
            "RR24I1", "RR24I2", "RR24I3", "RR24I4", "RR24I5", "RR24I6", "RR24I7", "RR24I8");
  }

  // 4
  @Test
  void 후보가_두_쪽에_걸쳐도_저장한_건_때문에_다음_쪽에서_건너뛰지_않는다() {
    // Given: 최신순 앞 48건은 대상 아님, 49~54번째는 정상 (한 쪽은 50건)
    for (int n = 1; n <= 54; n++) {
      notice("J", n);
    }
    for (int n = 1; n <= 48; n++) {
      notTarget("RR24J" + n);
    }

    // When
    round.runOnce();

    // Then
    List<String> expected = List.of("RR24J49", "RR24J50", "RR24J51", "RR24J52", "RR24J53");
    assertThat(aiCalledBidNos(5)).containsExactlyElementsOf(expected);
    assertThat(savedBidNos()).containsExactlyInAnyOrderElementsOf(expected);
  }
}
