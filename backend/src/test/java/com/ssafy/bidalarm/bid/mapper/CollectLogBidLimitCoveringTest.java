package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-BID-06.3 BID_LIMIT 성공 구간이 시각을 덮는지 (표 4·5·6의 구간 판단). */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class CollectLogBidLimitCoveringTest {

  private static final LocalDateTime START = LocalDateTime.of(2026, 12, 3, 8, 0);
  private static final LocalDateTime END = LocalDateTime.of(2026, 12, 3, 10, 0);

  @Autowired CollectLogMapper mapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM collect_log");
  }

  private void log(String jobType, String status) {
    jdbc.update(
        "INSERT INTO collect_log (job_type, range_start, range_end, status, started_at)"
            + " VALUES (?, ?, ?, ?, ?)",
        jobType,
        START,
        END,
        status,
        END);
  }

  @Test
  @DisplayName("[4] BID_LIMIT 성공 구간 안의 시각이면 true")
  void 구간_안이면_true() {
    log("BID_LIMIT", "SUCCESS");

    assertThat(mapper.existsBidLimitSuccessCovering(START.plusHours(1))).isTrue();
  }

  @Test
  @DisplayName("[4] 시각이 구간 시작과 같으면 true")
  void 시작과_같으면_true() {
    log("BID_LIMIT", "SUCCESS");

    assertThat(mapper.existsBidLimitSuccessCovering(START)).isTrue();
  }

  @Test
  @DisplayName("[4] 시각이 구간 끝과 같으면 true")
  void 끝과_같으면_true() {
    log("BID_LIMIT", "SUCCESS");

    assertThat(mapper.existsBidLimitSuccessCovering(END)).isTrue();
  }

  @Test
  @DisplayName("[5] 그 시각을 덮는 BID_LIMIT 행이 RUNNING·FAILED뿐이면 false (회귀 보호)")
  void 진행중_실패뿐이면_false() {
    log("BID_LIMIT", "RUNNING");
    log("BID_LIMIT", "FAILED");

    assertThat(mapper.existsBidLimitSuccessCovering(START.plusHours(1))).isFalse();
  }

  @Test
  @DisplayName("[5] 그 시각을 덮는 행이 BID 성공뿐이면 false (회귀 보호)")
  void BID_성공뿐이면_false() {
    log("BID", "SUCCESS");

    assertThat(mapper.existsBidLimitSuccessCovering(START.plusHours(1))).isFalse();
  }

  @Test
  @DisplayName("[6] 구간 시작 1초 전이면 false (회귀 보호)")
  void 시작_1초_전이면_false() {
    log("BID_LIMIT", "SUCCESS");

    assertThat(mapper.existsBidLimitSuccessCovering(START.minusSeconds(1))).isFalse();
  }

  @Test
  @DisplayName("[6] 구간 끝 1초 뒤면 false (회귀 보호)")
  void 끝_1초_뒤면_false() {
    log("BID_LIMIT", "SUCCESS");

    assertThat(mapper.existsBidLimitSuccessCovering(END.plusSeconds(1))).isFalse();
  }

  @Test
  @DisplayName("[6] collect_log가 비어 있으면 false (회귀 보호)")
  void 로그가_비면_false() {
    assertThat(mapper.existsBidLimitSuccessCovering(START)).isFalse();
  }
}
