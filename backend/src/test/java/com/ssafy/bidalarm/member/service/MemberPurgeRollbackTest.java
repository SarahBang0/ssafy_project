package com.ssafy.bidalarm.member.service;

import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.JAN_2_START;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.KST;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.clean;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.insertCompany;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.insertMember;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.insertTokens;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.refreshTokens;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.resetTokens;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.row;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.ssafy.bidalarm.member.mapper.MemberMapper;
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

/** FR-USER-09.3 두 번째 회원의 토큰 삭제가 실패하면 모두 되돌려지는지 (케이스 5). 고정 시계 2027-01-02 00:00 KST. */
@SpringBootTest
class MemberPurgeRollbackTest {

  private static final RuntimeException BOOM = new RuntimeException("회원 2 refresh 삭제 실패 흉내");

  /** 매퍼 호출 순서 ("purge:1", "deleteRefreshTokensByMember:1"처럼). */
  private static final List<String> CALLS = new CopyOnWriteArrayList<>();

  @TestConfiguration
  static class FailingSecondDeleteConfig {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(JAN_2_START, KST);
    }

    /** 회원 2의 refresh_token 삭제만 예외, 나머지는 원래 매퍼에게 위임한다. */
    @Bean
    @Primary
    MemberMapper failingMemberMapper(@Qualifier("memberMapper") MemberMapper real) {
      return (MemberMapper)
          Proxy.newProxyInstance(
              MemberMapper.class.getClassLoader(),
              new Class<?>[] {MemberMapper.class},
              (proxy, method, args) -> {
                if (method.getName().equals("purge")
                    || method.getName().equals("deleteRefreshTokensByMember")) {
                  CALLS.add(method.getName() + ":" + args[0]);
                }
                if (method.getName().equals("deleteRefreshTokensByMember")
                    && ((Long) args[0]) == 2L) {
                  throw BOOM;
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
    clean(jdbc);
    CALLS.clear();
    insertCompany(jdbc, 10);
    insertMember(jdbc, 1, 10, "kim@a.com", "김철수", "INACTIVE", LocalDate.of(2026, 12, 3));
    insertMember(jdbc, 2, 10, "lee@a.com", "이영희", "INACTIVE", LocalDate.of(2026, 11, 1));
    insertTokens(jdbc, 1);
    insertTokens(jdbc, 2);
  }

  @AfterEach
  void tearDown() {
    clean(jdbc);
  }

  // 5
  @Test
  void 두_번째_회원의_토큰_삭제가_실패하면_예외이고_두_회원_모두_정보와_토큰이_그대로다() {
    // Given 대상 2명, 첫 번째는 정상, 두 번째 refresh_token 삭제에서 예외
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
    // 첫 번째 회원의 UPDATE·토큰 삭제가 먼저 불렸어야 롤백을 확인한 것이다
    assertThat(CALLS).contains("purge:1", "deleteRefreshTokensByMember:1");
    int failing = CALLS.indexOf("deleteRefreshTokensByMember:2");
    assertThat(failing).isGreaterThan(CALLS.indexOf("purge:1"));
    assertThat(failing).isGreaterThan(CALLS.indexOf("deleteRefreshTokensByMember:1"));
    assertThat(row(jdbc, 1)).isEqualTo(before1);
    assertThat(row(jdbc, 2)).isEqualTo(before2);
    for (long id : new long[] {1, 2}) {
      assertThat(refreshTokens(jdbc, id)).isEqualTo(1);
      assertThat(resetTokens(jdbc, id)).isEqualTo(1);
    }
  }
}
