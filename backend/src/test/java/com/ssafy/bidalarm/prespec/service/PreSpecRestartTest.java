package com.ssafy.bidalarm.prespec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.bid.scheduler.CollectLogCleanupRunner;
import com.ssafy.bidalarm.bid.service.CollectLogRecorder;
import com.ssafy.bidalarm.global.client.G2bBidClient;
import com.ssafy.bidalarm.global.client.G2bPreSpecClient;
import com.ssafy.bidalarm.global.client.G2bRetrySleeper;
import com.ssafy.bidalarm.prespec.scheduler.PreSpecStartupRunner;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** FR-DATA-05.8 재기동 사전규격: 남은 RUNNING 정리 뒤 바로 한 회차. 가짜 Client + H2 + 고정 시계. */
@SpringBootTest
class PreSpecRestartTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 2, 18, 0, 20);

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

  @Autowired PreSpecCollectRound round;
  @Autowired CollectLogRecorder recorder;
  @Autowired MutableClock clock;
  @Autowired DataSource dataSource;
  @MockitoBean G2bPreSpecClient client;
  @MockitoBean G2bBidClient bidClient;
  @MockitoBean G2bRetrySleeper sleeper;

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

  private static LocalDateTime time(Object timestamp) {
    return ((Timestamp) timestamp).toLocalDateTime();
  }

  // 05.8-8
  @Test
  void 사전규격_회차는_BID_RUNNING이_정리된_뒤에도_독립으로_7일_구간을_받아_SUCCESS로_쓴다() {
    // Given: PRE_SPEC 마지막 SUCCESS 끝 12:00, BID RUNNING(11:30~14:00)이 남음
    jdbc.update(
        "INSERT INTO collect_log (job_type, range_start, range_end, status, started_at)"
            + " VALUES ('PRE_SPEC', ?, ?, 'SUCCESS', ?)",
        LocalDateTime.of(2026, 11, 25, 12, 0),
        LocalDateTime.of(2026, 12, 2, 12, 0),
        LocalDateTime.of(2026, 12, 2, 12, 0));
    jdbc.update(
        "INSERT INTO collect_log (job_type, range_start, range_end, status, started_at)"
            + " VALUES ('BID', ?, ?, 'RUNNING', ?)",
        LocalDateTime.of(2026, 12, 2, 11, 30),
        LocalDateTime.of(2026, 12, 2, 14, 0),
        LocalDateTime.of(2026, 12, 2, 14, 0));

    // When: 정리 → 바로 한 회차
    new CollectLogCleanupRunner(recorder, clock).run(null);
    new PreSpecStartupRunner(round).run(null);

    // Then: 남은 BID 행은 FAILED
    List<Map<String, Object>> failed =
        jdbc.queryForList("SELECT * FROM collect_log WHERE status = 'FAILED'");
    assertThat(failed).hasSize(1);
    assertThat(failed.get(0).get("JOB_TYPE")).isEqualTo("BID");
    assertThat(time(failed.get(0).get("FINISHED_AT"))).isEqualTo(NOW);

    // Then: 11/25 18:00~12/2 18:00을 받아 PRE_SPEC SUCCESS
    verify(client).fetchPage("202611251800", "202612021800", 1, 999);
    List<Map<String, Object>> success =
        jdbc.queryForList(
            "SELECT * FROM collect_log WHERE job_type = 'PRE_SPEC' AND status = 'SUCCESS'"
                + " AND range_end = ?",
            LocalDateTime.of(2026, 12, 2, 18, 0));
    assertThat(success).hasSize(1);
    assertThat(time(success.get(0).get("RANGE_START")))
        .isEqualTo(LocalDateTime.of(2026, 11, 25, 18, 0));
    assertThat(((Number) success.get(0).get("INSERTED_COUNT")).intValue()).isEqualTo(10);
  }
}
