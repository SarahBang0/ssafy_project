package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.global.client.G2bApiException;
import com.ssafy.bidalarm.global.client.G2bBidClient;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** FR-DATA-03.2 초기 적재 전체 실행. 가짜 Client(docs/samples) + H2 + 고정 시계(KST). */
@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class InitialBidLoaderTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 30, 14, 0);
  private static final LocalDateTime START = LocalDateTime.of(2026, 8, 30, 14, 0);

  static class MutableClock extends Clock {
    private Instant now;

    void setKst(LocalDateTime kst) {
      this.now = kst.atZone(KST).toInstant();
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

  @TestConfiguration
  static class FixedClockConfig {
    @Bean
    @Primary
    MutableClock testClock() {
      return new MutableClock();
    }
  }

  @Autowired InitialBidLoader loader;
  @Autowired MutableClock clock;
  @Autowired DataSource dataSource;
  @Autowired CollectLogMapper collectLogMapper;
  @MockitoBean G2bBidClient client;
  @MockitoSpyBean BidRangeIngestor ingestor;
  @MockitoSpyBean InitialLoadRangeCalculator calculator;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    clean();
    clock.setKst(NOW);
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt()))
        .thenReturn(BidSampleFixture.samplePage());
  }

  /** 커밋하는 테스트라 같은 H2를 쓰는 다른 테스트에 행을 남기지 않는다. */
  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    jdbc.update("DELETE FROM collect_log");
  }

  private void insertLog(String jobType, String status, LocalDateTime rangeEnd) {
    jdbc.update(
        "INSERT INTO collect_log (job_type, range_start, range_end, status, started_at)"
            + " VALUES (?, ?, ?, ?, ?)",
        jobType,
        rangeEnd.minusHours(2),
        rangeEnd,
        status,
        rangeEnd);
  }

  private int count(String table) {
    return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
  }

  private int bidSuccessCount(LocalDateTime start, LocalDateTime end) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM collect_log WHERE job_type = 'BID' AND status = 'SUCCESS'"
            + " AND range_start = ? AND range_end = ?",
        Integer.class,
        start,
        end);
  }

  private G2bApiException stubSecondRangeFails() {
    G2bApiException failure =
        new G2bApiException("22", "LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS");
    when(client.fetchPage(eq("202609301400"), anyString(), anyInt(), anyInt())).thenThrow(failure);
    return failure;
  }

  // 1
  @Test
  void 이력이_없으면_세_구간을_오래된_순으로_받고_저장한_뒤_SUCCESS_한_행을_쓴다() {
    // Given: collect_log 비어 있음, 현재 2026-11-30 14:00

    // When
    loader.load();

    // Then
    // BUG-172: 조회 기간 7일 미만 → 6일 창으로 나눠 부름
    InOrder order = inOrder(client);
    order.verify(client).fetchPage("202608301400", "202609051400", 1, 999);
    order.verify(client).fetchPage("202609051400", "202609111400", 1, 999);
    order.verify(client).fetchPage("202609111400", "202609171400", 1, 999);
    order.verify(client).fetchPage("202609171400", "202609231400", 1, 999);
    order.verify(client).fetchPage("202609231400", "202609291400", 1, 999);
    order.verify(client).fetchPage("202609291400", "202609301400", 1, 999);
    order.verify(client).fetchPage("202609301400", "202610061400", 1, 999);
    order.verify(client).fetchPage("202610061400", "202610121400", 1, 999);
    order.verify(client).fetchPage("202610121400", "202610181400", 1, 999);
    order.verify(client).fetchPage("202610181400", "202610241400", 1, 999);
    order.verify(client).fetchPage("202610241400", "202610301400", 1, 999);
    order.verify(client).fetchPage("202610301400", "202611051400", 1, 999);
    order.verify(client).fetchPage("202611051400", "202611111400", 1, 999);
    order.verify(client).fetchPage("202611111400", "202611171400", 1, 999);
    order.verify(client).fetchPage("202611171400", "202611231400", 1, 999);
    order.verify(client).fetchPage("202611231400", "202611291400", 1, 999);
    order.verify(client).fetchPage("202611291400", "202611301400", 1, 999);
    assertThat(count("bid_notice")).isGreaterThan(0);
    List<Map<String, Object>> rows =
        jdbc.queryForList("SELECT * FROM collect_log WHERE job_type = 'BID'");
    assertThat(rows).hasSize(1);
    Map<String, Object> row = rows.get(0);
    assertThat(row.get("STATUS")).isEqualTo("SUCCESS");
    assertThat(((Timestamp) row.get("RANGE_START")).toLocalDateTime()).isEqualTo(START);
    assertThat(((Timestamp) row.get("RANGE_END")).toLocalDateTime()).isEqualTo(NOW);
    assertThat(((Timestamp) row.get("STARTED_AT")).toLocalDateTime()).isEqualTo(NOW);
    assertThat(row.get("FINISHED_AT")).isNull();
    assertThat(row.get("ERROR_CODE")).isNull();
    assertThat(row.get("ERROR_MESSAGE")).isNull();
    assertThat(collectLogMapper.findLastBidSuccessEnd()).contains(NOW);
  }

  // 2
  @Test
  void 세_구간_결과를_더해_IngestResult로_돌려준다() {
    // Given
    doReturn(new IngestResult(1, 2, 0))
        .doReturn(new IngestResult(1, 0, 0))
        .doReturn(new IngestResult(1, 3, 1))
        .when(ingestor)
        .ingest(any());

    // When
    IngestResult result = loader.load();

    // Then
    assertThat(result).isEqualTo(new IngestResult(3, 5, 1));
  }

  // 3
  @Test
  void 세_구간_모두_0건이어도_성공하고_SUCCESS를_쓴다() {
    // Given
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt()))
        .thenReturn(BidSampleFixture.emptyPage());

    // When
    IngestResult result = loader.load();

    // Then
    // BUG-172: 조회 기간 7일 미만 → 6일 창으로 나눠 부름
    assertThat(result).isEqualTo(new IngestResult(17, 0, 0));
    assertThat(bidSuccessCount(START, NOW)).isEqualTo(1);
  }

  // 4
  @Test
  void 두_번째_구간이_실패하면_같은_예외를_던지고_SUCCESS_없이_첫_구간_데이터만_남는다(CapturedOutput output) {
    // Given
    G2bApiException failure = stubSecondRangeFails();

    // When / Then
    assertThatThrownBy(() -> loader.load()).isSameAs(failure);
    verify(client, never()).fetchPage(eq("202610301400"), anyString(), anyInt(), anyInt());
    assertThat(count("collect_log")).isZero();
    assertThat(count("bid_notice")).isGreaterThan(0);
    assertThat(output.getAll()).contains("ERROR").contains("202609301400");
  }

  // 5
  @Test
  void 실패한_뒤_다시_실행하면_처음_구간부터_받고_행_수는_한_번에_성공했을_때와_같다() {
    // Given
    G2bApiException failure = stubSecondRangeFails();
    assertThatThrownBy(() -> loader.load()).isSameAs(failure);
    when(client.fetchPage(eq("202609301400"), anyString(), anyInt(), anyInt()))
        .thenReturn(BidSampleFixture.samplePage());
    clearInvocations(client);

    // When
    loader.load();

    // Then
    // BUG-172: 조회 기간 7일 미만 → 6일 창으로 나눠 부름
    InOrder order = inOrder(client);
    order.verify(client).fetchPage("202608301400", "202609051400", 1, 999);
    order.verify(client).fetchPage("202609051400", "202609111400", 1, 999);
    order.verify(client).fetchPage("202609111400", "202609171400", 1, 999);
    order.verify(client).fetchPage("202609171400", "202609231400", 1, 999);
    order.verify(client).fetchPage("202609231400", "202609291400", 1, 999);
    order.verify(client).fetchPage("202609291400", "202609301400", 1, 999);
    order.verify(client).fetchPage("202609301400", "202610061400", 1, 999);
    order.verify(client).fetchPage("202610061400", "202610121400", 1, 999);
    order.verify(client).fetchPage("202610121400", "202610181400", 1, 999);
    order.verify(client).fetchPage("202610181400", "202610241400", 1, 999);
    order.verify(client).fetchPage("202610241400", "202610301400", 1, 999);
    order.verify(client).fetchPage("202610301400", "202611051400", 1, 999);
    order.verify(client).fetchPage("202611051400", "202611111400", 1, 999);
    order.verify(client).fetchPage("202611111400", "202611171400", 1, 999);
    order.verify(client).fetchPage("202611171400", "202611231400", 1, 999);
    order.verify(client).fetchPage("202611231400", "202611291400", 1, 999);
    order.verify(client).fetchPage("202611291400", "202611301400", 1, 999);
    assertThat(count("bid_notice")).isEqualTo(10);
    assertThat(bidSuccessCount(START, NOW)).isEqualTo(1);
  }

  // 6
  @Test
  void BID_SUCCESS가_이미_있으면_Client를_부르지_않고_collect_log가_그대로이며_0건을_돌려준다() {
    // Given
    insertLog("BID", "SUCCESS", LocalDateTime.of(2026, 11, 30, 12, 0));

    // When
    IngestResult result = loader.load();

    // Then
    verify(client, never()).fetchPage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(count("collect_log")).isEqualTo(1);
    assertThat(result).isEqualTo(new IngestResult(0, 0, 0));
  }

  // 7
  @Test
  void PRE_SPEC_SUCCESS와_BID_FAILED_RUNNING만_있으면_이력_없음으로_보고_적재한다() {
    // Given
    insertLog("PRE_SPEC", "SUCCESS", LocalDateTime.of(2026, 11, 30, 13, 0));
    insertLog("BID", "FAILED", LocalDateTime.of(2026, 11, 30, 12, 0));
    insertLog("BID", "RUNNING", LocalDateTime.of(2026, 11, 30, 13, 30));

    // When
    loader.load();

    // Then
    // BUG-172: 조회 기간 7일 미만 → 6일 창으로 나눠 부름
    verify(client, times(17)).fetchPage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(bidSuccessCount(START, NOW)).isEqualTo(1);
  }

  // 8
  @Test
  void 적재_중_시계가_흘러도_구간은_한_번만_계산하고_시작_시각과_끝은_처음_14시다() {
    // Given
    doAnswer(
            invocation -> {
              clock.setKst(LocalDateTime.of(2026, 11, 30, 14, 5));
              return invocation.callRealMethod();
            })
        .doCallRealMethod()
        .when(ingestor)
        .ingest(any());

    // When
    loader.load();

    // Then
    verify(calculator, times(1)).calculate();
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT * FROM collect_log WHERE job_type = 'BID' AND status = 'SUCCESS'");
    assertThat(rows).hasSize(1);
    assertThat(((Timestamp) rows.get(0).get("STARTED_AT")).toLocalDateTime()).isEqualTo(NOW);
    assertThat(((Timestamp) rows.get(0).get("RANGE_END")).toLocalDateTime()).isEqualTo(NOW);
  }
}
