package com.ssafy.bidalarm.member.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-USER-02.13 Refresh 행 발급 시각. H2 + 고정 시계(KST 2026-12-14 10:00 = T). */
@SpringBootTest
class RefreshTokenServiceTest {

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-14T01:00:00Z"), ZoneId.of("Asia/Seoul"));
    }
  }

  @Autowired RefreshTokenService refreshTokenService;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'name@company.com', 'x', '홍길동', 'OWNER', 'ACTIVE')");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  // 2
  @Test
  void 발급하면_행의_expires_at은_T_2시간이고_created_at은_T이다() {
    // Given 시계 T, 회원 하나

    // When
    refreshTokenService.issue(1);

    // Then
    Map<String, Object> row = jdbc.queryForMap("SELECT expires_at, created_at FROM refresh_token");
    assertThat(((Timestamp) row.get("expires_at")).toLocalDateTime())
        .isEqualTo(LocalDateTime.of(2026, 12, 14, 12, 0, 0));
    assertThat(((Timestamp) row.get("created_at")).toLocalDateTime())
        .isEqualTo(LocalDateTime.of(2026, 12, 14, 10, 0, 0));
  }
}
