package com.ssafy.bidalarm.member.service;

import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.KST;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.T1200;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.insertCompany;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.row;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.ssafy.bidalarm.member.mapper.MemberOauthMapper;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * FR-USER-10.3 두 번째 회원의 member_oauth 삭제가 실패하면 모두 되돌려지는지 (케이스 10). 시계는 2026-12-03 12:00 KST 고정, 두 회원
 * 모두 11-03 탈퇴(30일째).
 */
@SpringBootTest
class MemberPurgeGoogleRollbackTest {

  private static final RuntimeException BOOM = new RuntimeException("회원 2 member_oauth 삭제 실패 흉내");

  /** 매퍼 호출 기록 ("deleteByMember:1"처럼). */
  private static final List<String> CALLS = new CopyOnWriteArrayList<>();

  @TestConfiguration
  static class FailingOauthDeleteConfig {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(T1200, KST);
    }

    /** 회원 2의 연결 삭제만 예외, 나머지는 원래 매퍼에게 위임한다. */
    @Bean
    @Primary
    MemberOauthMapper failingMemberOauthMapper(
        @Qualifier("memberOauthMapper") MemberOauthMapper real) {
      return (MemberOauthMapper)
          Proxy.newProxyInstance(
              MemberOauthMapper.class.getClassLoader(),
              new Class<?>[] {MemberOauthMapper.class},
              (proxy, method, args) -> {
                if (method.getName().equals("deleteByMember")) {
                  CALLS.add("deleteByMember:" + args[0]);
                  if (((Long) args[0]) == 2L) {
                    throw BOOM;
                  }
                }
                try {
                  return method.invoke(real, args);
                } catch (InvocationTargetException e) {
                  throw e.getCause();
                }
              });
    }
  }

  @Autowired JdbcTemplate jdbc;
  @Autowired MemberPurgeService service;

  @BeforeEach
  void setUp() {
    MemberPurgeFixtures.clean(jdbc);
    CALLS.clear();
    for (long id : new long[] {1, 2}) {
      insertCompany(jdbc, 10 + id);
      jdbc.update(
          "INSERT INTO member (id, company_id, email, password_hash, name, role, status,"
              + " withdrawn_on, updated_at) VALUES (?, ?, ?, NULL, '구글회원', 'OWNER', 'INACTIVE', ?, ?)",
          id,
          10 + id,
          "user" + id + "@gmail.com",
          LocalDate.of(2026, 11, 3),
          MemberPurgeFixtures.OLD);
      jdbc.update(
          "INSERT INTO member_oauth (member_id, provider, provider_user_id) VALUES (?, 'GOOGLE', ?)",
          id,
          "sub-" + id);
    }
  }

  @AfterEach
  void tearDown() {
    MemberPurgeFixtures.clean(jdbc);
  }

  // 10
  @Test
  void member_oauth_삭제가_실패하면_예외이고_두_회원의_정보와_연결_행이_모두_그대로다() {
    // Given
    Map<String, Object> before1 = row(jdbc, 1);
    Map<String, Object> before2 = row(jdbc, 2);

    // When
    Throwable thrown = catchThrowable(service::purge);

    // Then 테스트가 던진 바로 그 예외
    assertThat(thrown).isNotNull();
    Throwable cause = thrown;
    while (cause != BOOM && cause.getCause() != null) {
      cause = cause.getCause();
    }
    assertThat(cause).isSameAs(BOOM);
    // 실제로 삭제가 불렸어야 롤백을 확인한 것이다
    assertThat(CALLS).contains("deleteByMember:2");
    assertThat(row(jdbc, 1)).isEqualTo(before1);
    assertThat(row(jdbc, 2)).isEqualTo(before2);
    assertThat(
            jdbc.queryForList("SELECT member_id FROM member_oauth ORDER BY member_id", Long.class))
        .containsExactly(1L, 2L);
  }
}
