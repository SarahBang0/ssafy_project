package com.ssafy.bidalarm.prespec.service;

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

import com.ssafy.bidalarm.bid.service.InitialLoadRangeCalculator;
import com.ssafy.bidalarm.global.client.G2bCallException;
import com.ssafy.bidalarm.global.client.G2bPreSpecClient;
import com.ssafy.bidalarm.global.client.G2bRetrySleeper;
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

/** FR-DATA-09.6 사전규격 초기 적재 전체 실행. 가짜 Client(docs/samples) + H2 + 고정 시계(KST). */
@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class InitialPreSpecLoaderTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 2, 14, 0);
  private static final LocalDateTime START = LocalDateTime.of(2026, 9, 2, 14, 0);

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

  @Autowired InitialPreSpecLoader loader;
  @Autowired PreSpecCollectRound round;
  @Autowired MutableClock clock;
  @Autowired DataSource dataSource;
  @MockitoBean G2bPreSpecClient client;
  @MockitoBean G2bRetrySleeper sleeper;
  @MockitoSpyBean PreSpecRangeIngestor ingestor;
  @MockitoSpyBean InitialLoadRangeCalculator calculator;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    clean();
    clock.setKst(NOW);
    when(client.fetchPage(anyString(), anyString(), anyInt(), anyInt()))
        .thenReturn(PreSpecSampleFixture.samplePage());
  }

  /** 커밋하는 테스트라 같은 H2를 쓰는 다른 테스트에 행을 남기지 않는다. */
  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    for (String no : PreSpecSampleFixture.numbers()) {
      jdbc.update("DELETE FROM pre_spec WHERE pre_spec_no = ?", no);
    }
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

  private int logCount() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM collect_log", Integer.class);
  }

  private int preSpecCount() {
    int count = 0;
    for (String no : PreSpecSampleFixture.numbers()) {
      count +=
          jdbc.queryForObject(
              "SELECT COUNT(*) FROM pre_spec WHERE pre_spec_no = ?", Integer.class, no);
    }
    return count;
  }

  private int logCount(String jobType, String status) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM collect_log WHERE job_type = ? AND status = ?",
        Integer.class,
        jobType,
        status);
  }

  private G2bCallException stubSecondRangeFails() {
    G2bCallException failure = new G2bCallException("호출 실패", new RuntimeException("timeout"));
    when(client.fetchPage(eq("202610021400"), anyString(), anyInt(), anyInt())).thenThrow(failure);
    return failure;
  }

  // 케이스 1
  @Test
  void 이력이_없으면_세_구간을_오래된_순으로_받고_저장한_뒤_PRE_SPEC_SUCCESS_한_행을_쓴다() {
    // Given: collect_log 비어 있음, 현재 2026-12-02 14:00

    // When
    loader.load();

    // Then
    InOrder order = inOrder(client);
    order.verify(client).fetchPage("202609021400", "202610021400", 1, 999);
    order.verify(client).fetchPage("202610021400", "202611021400", 1, 999);
    order.verify(client).fetchPage("202611021400", "202612021400", 1, 999);
    verify(client, times(3)).fetchPage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(preSpecCount()).isEqualTo(10);
    List<Map<String, Object>> rows =
        jdbc.queryForList("SELECT * FROM collect_log WHERE job_type = 'PRE_SPEC'");
    assertThat(rows).hasSize(1);
    Map<String, Object> row = rows.get(0);
    assertThat(row.get("STATUS")).isEqualTo("SUCCESS");
    assertThat(((Timestamp) row.get("RANGE_START")).toLocalDateTime()).isEqualTo(START);
    assertThat(((Timestamp) row.get("RANGE_END")).toLocalDateTime()).isEqualTo(NOW);
    assertThat(((Timestamp) row.get("STARTED_AT")).toLocalDateTime()).isEqualTo(NOW);
    assertThat(logCount()).isEqualTo(1);
  }

  // 케이스 2
  @Test
  void 초기_적재_직후_한_회차는_지금_7일전부터_받는다() {
    // Given: 초기 적재를 먼저 한 번 돌림 (예외로 끊기면 이 테스트도 실패)
    loader.load();
    clearInvocations(client);

    // When
    round.runOnce();

    // Then
    verify(client).fetchPage("202611251400", "202612021400", 1, 999);
  }

  // 케이스 3
  @Test
  void 세_구간_결과를_더해_돌려주고_0건_구간이_있어도_SUCCESS를_쓴다() {
    // Given
    doReturn(new PreSpecIngestResult(1, 2, 0))
        .doReturn(new PreSpecIngestResult(1, 0, 0))
        .doReturn(new PreSpecIngestResult(1, 3, 1))
        .when(ingestor)
        .ingest(any());

    // When
    PreSpecIngestResult result = loader.load();

    // Then
    assertThat(result).isEqualTo(new PreSpecIngestResult(3, 5, 1));
    assertThat(logCount("PRE_SPEC", "SUCCESS")).isEqualTo(1);
  }

  // 케이스 4
  @Test
  void 두_번째_구간이_실패하면_같은_예외를_던지고_SUCCESS_없이_첫_구간_데이터만_남는다(CapturedOutput output) {
    // Given
    G2bCallException failure = stubSecondRangeFails();

    // When / Then
    assertThatThrownBy(() -> loader.load()).isSameAs(failure);
    verify(client, times(5)).fetchPage(anyString(), anyString(), anyInt(), anyInt());
    verify(client, never()).fetchPage(eq("202611021400"), anyString(), anyInt(), anyInt());
    assertThat(logCount("PRE_SPEC", "SUCCESS")).isZero();
    assertThat(preSpecCount()).isEqualTo(10);
    assertThat(output.getAll()).contains("ERROR").contains("202610021400~202611021400");
  }

  // 케이스 5
  @Test
  void 실패한_뒤_다시_실행하면_처음_구간부터_받고_행_수는_늘지_않는다() {
    // Given
    G2bCallException failure = stubSecondRangeFails();
    assertThatThrownBy(() -> loader.load()).isSameAs(failure);
    when(client.fetchPage(eq("202610021400"), anyString(), anyInt(), anyInt()))
        .thenReturn(PreSpecSampleFixture.samplePage());
    clearInvocations(client);

    // When
    loader.load();

    // Then
    InOrder order = inOrder(client);
    order.verify(client).fetchPage("202609021400", "202610021400", 1, 999);
    order.verify(client).fetchPage("202610021400", "202611021400", 1, 999);
    order.verify(client).fetchPage("202611021400", "202612021400", 1, 999);
    verify(client, times(3)).fetchPage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(preSpecCount()).isEqualTo(10);
    assertThat(logCount("PRE_SPEC", "SUCCESS")).isEqualTo(1);
  }

  // 케이스 6
  @Test
  void PRE_SPEC_SUCCESS가_이미_있으면_Client를_부르지_않고_collect_log가_그대로이며_0건을_돌려준다() {
    // Given
    insertLog("PRE_SPEC", "SUCCESS", LocalDateTime.of(2026, 12, 2, 12, 0));

    // When
    PreSpecIngestResult result = loader.load();

    // Then
    verify(client, never()).fetchPage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(logCount()).isEqualTo(1);
    assertThat(result).isEqualTo(new PreSpecIngestResult(0, 0, 0));
  }

  // 케이스 7
  @Test
  void BID_SUCCESS와_PRE_SPEC_FAILED_RUNNING만_있으면_이력_없음으로_보고_적재한다() {
    // Given
    insertLog("BID", "SUCCESS", LocalDateTime.of(2026, 12, 2, 13, 0));
    insertLog("PRE_SPEC", "FAILED", LocalDateTime.of(2026, 12, 2, 12, 0));
    insertLog("PRE_SPEC", "RUNNING", LocalDateTime.of(2026, 12, 2, 13, 30));

    // When
    loader.load();

    // Then
    verify(client, times(3)).fetchPage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(logCount("PRE_SPEC", "SUCCESS")).isEqualTo(1);
    assertThat(logCount("BID", "SUCCESS")).isEqualTo(1);
    assertThat(logCount()).isEqualTo(4);
  }

  // 케이스 8
  @Test
  void 적재_중_시계가_흘러도_구간은_한_번만_계산하고_시작_시각과_끝은_처음_14시다() {
    // Given
    doAnswer(
            invocation -> {
              clock.setKst(LocalDateTime.of(2026, 12, 2, 15, 0));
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
            "SELECT * FROM collect_log WHERE job_type = 'PRE_SPEC' AND status = 'SUCCESS'");
    assertThat(rows).hasSize(1);
    assertThat(((Timestamp) rows.get(0).get("STARTED_AT")).toLocalDateTime()).isEqualTo(NOW);
    assertThat(((Timestamp) rows.get(0).get("RANGE_END")).toLocalDateTime()).isEqualTo(NOW);
  }
}
