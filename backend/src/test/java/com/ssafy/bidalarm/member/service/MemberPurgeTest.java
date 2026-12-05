package com.ssafy.bidalarm.member.service;

import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.JAN_1_END;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.JAN_2_START;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.clean;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.freezeUpdatedAt;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.insertCompany;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.insertMember;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.insertTokens;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.insertWatch;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.refreshTokens;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.resetTokens;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.row;
import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.member.service.MemberPurgeFixtures.MutableClock;
import java.time.Instant;
import java.time.LocalDate;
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

/** FR-USER-09.3 30일 지난 회원 정보 지우기 (케이스 1~3). H2 + 바꿀 수 있는 KST 시계. */
@SpringBootTest
class MemberPurgeTest {

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    MutableClock mutableClock() {
      return new MutableClock();
    }
  }

  private static final LocalDate DEC_3 = LocalDate.of(2026, 12, 3);

  @Autowired JdbcTemplate jdbc;
  @Autowired MutableClock clock;
  @Autowired MemberPurgeService service;

  @BeforeEach
  void setUp() {
    clean(jdbc);
    insertCompany(jdbc, 10);
  }

  @AfterEach
  void tearDown() {
    clean(jdbc);
  }

  /** 김철수(id 1)가 2026-12-03에 탈퇴, 토큰과 찜이 있다. */
  private void withdrawnKim() {
    insertMember(jdbc, 1, 10, "kim@a.com", "김철수", "INACTIVE", DEC_3);
    insertTokens(jdbc, 1);
    insertWatch(jdbc, 10, 1, "R26BK00000001");
  }

  private void purgeAt(Instant now, int expectedCount) {
    clock.set(now);
    assertThat(service.purge()).isEqualTo(expectedCount);
  }

  // 1
  @Test
  void 탈퇴_29일째_밤_23시59분59초에는_아무것도_지우지_않는다() {
    // Given 2026-12-03 탈퇴, 시계 2027-01-01 23:59:59 KST
    withdrawnKim();
    Map<String, Object> before = row(jdbc, 1);
    clock.set(JAN_1_END);

    // When
    int purged = service.purge();

    // Then
    assertThat(purged).isZero();
    assertThat(row(jdbc, 1)).isEqualTo(before);
    assertThat(refreshTokens(jdbc, 1)).isEqualTo(1);
    assertThat(resetTokens(jdbc, 1)).isEqualTo(1);
  }

  // 1
  @Test
  void 탈퇴_30일째_0시에_이메일_이름_해시를_지우고_토큰_행을_없앤다() {
    // Given 2026-12-03 탈퇴, 시계 2027-01-02 00:00:00 KST
    withdrawnKim();
    clock.set(JAN_2_START);

    // When
    int purged = service.purge();

    // Then
    assertThat(purged).isEqualTo(1);
    Map<String, Object> after = row(jdbc, 1);
    assertThat(after.get("email")).isEqualTo("withdrawn-1");
    assertThat(after.get("name")).isEqualTo("탈퇴한 회원");
    assertThat(after.get("password_hash")).isEqualTo("");
    assertThat(refreshTokens(jdbc, 1)).isZero();
    assertThat(resetTokens(jdbc, 1)).isZero();
  }

  // 1
  @Test
  void 지워도_id_회사_역할_상태_탈퇴일과_찜은_그대로다() {
    // Given
    withdrawnKim();

    // When
    purgeAt(JAN_2_START, 1);

    // Then
    Map<String, Object> after = row(jdbc, 1);
    assertThat(((Number) after.get("id")).longValue()).isEqualTo(1L);
    assertThat(((Number) after.get("company_id")).longValue()).isEqualTo(10L);
    assertThat(after.get("role")).isEqualTo("OWNER");
    assertThat(after.get("status")).isEqualTo("INACTIVE");
    assertThat(after.get("withdrawn_on").toString()).isEqualTo("2026-12-03");
    assertThat(
            jdbc.queryForObject("SELECT COUNT(*) FROM watch WHERE created_by = 1", Integer.class))
        .isEqualTo(1);
  }

  // 2
  @Test
  void 탈퇴_30일_지난_회원만_지우고_나머지_3명은_정보와_토큰이_그대로다() {
    // Given 11/1 탈퇴(2), 김철수 12/3 탈퇴(1) = 대상 / ACTIVE(3), 12/4 탈퇴(4), 탈퇴일 NULL INACTIVE(5)
    insertMember(jdbc, 1, 10, "kim@a.com", "김철수", "INACTIVE", DEC_3);
    insertMember(jdbc, 2, 10, "lee@a.com", "이영희", "INACTIVE", LocalDate.of(2026, 11, 1));
    insertMember(jdbc, 3, 10, "park@a.com", "박민수", "ACTIVE", null);
    insertMember(jdbc, 4, 10, "choi@a.com", "최지우", "INACTIVE", LocalDate.of(2026, 12, 4));
    insertMember(jdbc, 5, 10, "jung@a.com", "정하나", "INACTIVE", null);
    for (long id = 1; id <= 5; id++) {
      insertTokens(jdbc, id);
    }
    Map<String, Object> before3 = row(jdbc, 3);
    Map<String, Object> before4 = row(jdbc, 4);
    Map<String, Object> before5 = row(jdbc, 5);
    clock.set(JAN_2_START);

    // When
    int purged = service.purge();

    // Then
    assertThat(purged).isEqualTo(2);
    assertThat(row(jdbc, 1).get("email")).isEqualTo("withdrawn-1");
    assertThat(row(jdbc, 2).get("email")).isEqualTo("withdrawn-2");
    assertThat(row(jdbc, 3)).isEqualTo(before3);
    assertThat(row(jdbc, 4)).isEqualTo(before4);
    assertThat(row(jdbc, 5)).isEqualTo(before5);
    for (long id : new long[] {3, 4, 5}) {
      assertThat(refreshTokens(jdbc, id)).isEqualTo(1);
      assertThat(resetTokens(jdbc, id)).isEqualTo(1);
    }
    for (long id : new long[] {1, 2}) {
      assertThat(refreshTokens(jdbc, id)).isZero();
      assertThat(resetTokens(jdbc, id)).isZero();
    }
  }

  // 3
  @Test
  void 지운_직후_다시_지우면_0이고_값과_updated_at이_그대로다() {
    // Given 이미 지운 회원, updated_at을 오래된 고정 값으로 되돌려 둠
    withdrawnKim();
    purgeAt(JAN_2_START, 1);
    freezeUpdatedAt(jdbc, 1);
    Map<String, Object> before = row(jdbc, 1);

    // When
    int purged = service.purge();

    // Then
    assertThat(purged).isZero();
    assertThat(row(jdbc, 1)).isEqualTo(before);
  }
}
