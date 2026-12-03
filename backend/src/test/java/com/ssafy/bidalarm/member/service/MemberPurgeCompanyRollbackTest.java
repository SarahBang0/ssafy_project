package com.ssafy.bidalarm.member.service;

import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.JAN_2_START;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.KST;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.OLD;
import static com.ssafy.bidalarm.member.service.MemberPurgeFixtures.clean;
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

/** FR-USER-09.4 회사 정보 지우기가 실패하면 같은 실행의 회원 정보·토큰도 되돌려지는지 (케이스 6). 고정 시계 2027-01-02 00:00 KST. */
@SpringBootTest
class MemberPurgeCompanyRollbackTest {

  private static final RuntimeException BOOM = new RuntimeException("회사 정보 지우기 실패 흉내");

  /** 매퍼 호출 순서 ("purge:1", "deleteRefreshTokensByMember:1", "purgeCompanies"). */
  private static final List<String> CALLS = new CopyOnWriteArrayList<>();

  @TestConfiguration
  static class FailingPurgeCompaniesConfig {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(JAN_2_START, KST);
    }

    /** purgeCompanies만 예외, 나머지는 원래 매퍼에게 위임한다. */
    @Bean
    @Primary
    MemberMapper failingMemberMapper(@Qualifier("memberMapper") MemberMapper real) {
      return (MemberMapper)
          Proxy.newProxyInstance(
              MemberMapper.class.getClassLoader(),
              new Class<?>[] {MemberMapper.class},
              (proxy, method, args) -> {
                String name = method.getName();
                if (name.equals("purgeCompanies")) {
                  CALLS.add(name);
                  throw BOOM;
                }
                if (name.equals("purge") || name.equals("deleteRefreshTokensByMember")) {
                  CALLS.add(name + ":" + args[0]);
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
    jdbc.update(
        "INSERT INTO company (id, name, business_no, updated_at)"
            + " VALUES (10, '가나다건설', '123-45-67890', ?)",
        OLD);
    insertMember(jdbc, 1, 10, "kim@a.com", "김철수", "INACTIVE", LocalDate.of(2026, 12, 3));
    insertTokens(jdbc, 1);
  }

  @AfterEach
  void tearDown() {
    clean(jdbc);
  }

  private Map<String, Object> companyRow() {
    return jdbc.queryForMap("SELECT id, name, business_no, updated_at FROM company WHERE id = 10");
  }

  // 6
  @Test
  void 회사_정보_지우기가_실패하면_예외이고_회원_정보와_토큰과_회사가_모두_그대로다() {
    // Given 회원 1이 지울 대상이고 회사 정보 지우기에서 예외
    Map<String, Object> beforeMember = row(jdbc, 1);
    Map<String, Object> beforeCompany = companyRow();

    // When
    Throwable thrown = catchThrowable(service::purge);

    // Then 테스트가 던진 바로 그 예외
    assertThat(thrown).isNotNull();
    Throwable cause = thrown;
    while (cause != BOOM && cause.getCause() != null) {
      cause = cause.getCause();
    }
    assertThat(cause).isSameAs(BOOM);
    // 회원 UPDATE·토큰 삭제가 먼저 불렸어야 롤백을 확인한 것이다
    assertThat(CALLS).contains("purge:1", "deleteRefreshTokensByMember:1", "purgeCompanies");
    int failing = CALLS.indexOf("purgeCompanies");
    assertThat(failing).isGreaterThan(CALLS.indexOf("purge:1"));
    assertThat(failing).isGreaterThan(CALLS.indexOf("deleteRefreshTokensByMember:1"));
    assertThat(row(jdbc, 1)).isEqualTo(beforeMember);
    assertThat(refreshTokens(jdbc, 1)).isEqualTo(1);
    assertThat(resetTokens(jdbc, 1)).isEqualTo(1);
    assertThat(companyRow()).isEqualTo(beforeCompany);
  }
}
