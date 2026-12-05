package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.scheduler.CollectLogCleanupRunner;
import com.ssafy.bidalarm.global.client.G2bBidClient;
import com.ssafy.bidalarm.global.client.G2bLimitClient;
import com.ssafy.bidalarm.global.client.G2bPreSpecClient;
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

/** FR-DATA-07.5 재기동 제한: 남은 BID_LIMIT RUNNING이 FAILED로 정리된다. H2 + 고정 시계. */
@SpringBootTest
class LimitRestartTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 18, 0, 20);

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

  @Autowired CollectLogRecorder recorder;
  @Autowired MutableClock clock;
  @Autowired DataSource dataSource;
  @MockitoBean G2bLimitClient limitClient;
  @MockitoBean G2bBidClient bidClient;
  @MockitoBean G2bPreSpecClient preSpecClient;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM collect_log");
    clock.setKst(NOW);
  }

  /** 커밋하는 테스트라 같은 H2를 쓰는 다른 테스트에 행을 남기지 않는다. */
  @AfterEach
  void tearDown() {
    jdbc.update("DELETE FROM collect_log");
  }

  // 07.5-8 ③ (수용 기준 10)
  @Test
  void 앱을_다시_켜면_남은_BID_LIMIT_RUNNING도_FAILED로_정리된다() {
    // Given
    jdbc.update(
        "INSERT INTO collect_log (job_type, range_start, range_end, status, started_at)"
            + " VALUES ('BID_LIMIT', ?, ?, 'RUNNING', ?)",
        LocalDateTime.of(2026, 12, 5, 11, 30),
        LocalDateTime.of(2026, 12, 5, 14, 0),
        LocalDateTime.of(2026, 12, 5, 14, 0));

    // When
    new CollectLogCleanupRunner(recorder, clock).run(null);

    // Then
    List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM collect_log");
    assertThat(rows).hasSize(1);
    assertThat(rows.get(0).get("JOB_TYPE")).isEqualTo("BID_LIMIT");
    assertThat(rows.get(0).get("STATUS")).isEqualTo("FAILED");
    assertThat(((Timestamp) rows.get(0).get("FINISHED_AT")).toLocalDateTime()).isEqualTo(NOW);
  }
}
