package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-DATA-07.5 collect_log.job_type CHECK가 BID_LIMIT을 받고 다른 값은 막는다 (H2). */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class CollectLogJobTypeCheckTest {

  private static final LocalDateTime T = LocalDateTime.of(2026, 12, 5, 12, 0);

  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    // 테스트 트랜잭션 안에서 비우므로 끝나면 롤백된다.
    jdbc.update("DELETE FROM collect_log");
  }

  private void insert(String jobType) {
    jdbc.update(
        "INSERT INTO collect_log (job_type, range_start, range_end, status, started_at)"
            + " VALUES (?, ?, ?, 'RUNNING', ?)",
        jobType,
        T.minusHours(2),
        T,
        T);
  }

  // 07.5-9 ①
  @Test
  void BID_LIMIT은_job_type으로_들어간다() {
    assertThatCode(() -> insert("BID_LIMIT")).doesNotThrowAnyException();

    assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM collect_log", Integer.class)).isEqualTo(1);
  }

  // 07.5-9 ② (회귀 보호: 지금도 막힘)
  @Test
  void 알_수_없는_종류_XXX는_막힌다() {
    assertThatThrownBy(() -> insert("XXX")).isInstanceOf(DataIntegrityViolationException.class);
  }
}
