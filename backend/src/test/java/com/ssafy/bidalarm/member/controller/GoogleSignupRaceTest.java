package com.ssafy.bidalarm.member.controller;

import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.EMAIL;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.KST;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.SUB;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.T1200;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.counts;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.signupRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.GoogleTicketProvider;
import com.ssafy.bidalarm.global.auth.GoogleTicketProvider.Purpose;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import com.ssafy.bidalarm.member.mapper.MemberOauthMapper;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-USER-10.3 동시 가입 흉내 (케이스 7 둘째). 미리 조회(existsByEmail·existsByGoogleSub)가 늘 「없음」이라 UNIQUE가 저장
 * 단계에서 걸릴 때 409이고 company·member 행이 남지 않는지.
 */
@SpringBootTest
@AutoConfigureMockMvc
class GoogleSignupRaceTest {

  /** 어떤 미리 조회 메서드가 불렸는지 (흉내가 실제로 쓰였는지 확인). */
  private static final List<String> CALLS = new CopyOnWriteArrayList<>();

  @TestConfiguration
  static class RacingMapperConfig {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(T1200, KST);
    }

    @Bean
    @Primary
    MemberMapper racingMemberMapper(@Qualifier("memberMapper") MemberMapper real) {
      return (MemberMapper)
          Proxy.newProxyInstance(
              MemberMapper.class.getClassLoader(),
              new Class<?>[] {MemberMapper.class},
              (proxy, method, args) -> {
                if (method.getName().equals("existsByEmail")) {
                  CALLS.add("existsByEmail");
                  return false;
                }
                try {
                  return method.invoke(real, args);
                } catch (InvocationTargetException e) {
                  throw e.getCause();
                }
              });
    }

    @Bean
    @Primary
    MemberOauthMapper racingMemberOauthMapper(
        @Qualifier("memberOauthMapper") MemberOauthMapper real) {
      return (MemberOauthMapper)
          Proxy.newProxyInstance(
              MemberOauthMapper.class.getClassLoader(),
              new Class<?>[] {MemberOauthMapper.class},
              (proxy, method, args) -> {
                if (method.getName().equals("existsByGoogleSub")) {
                  CALLS.add("existsByGoogleSub");
                  return false;
                }
                try {
                  return method.invoke(real, args);
                } catch (InvocationTargetException e) {
                  throw e.getCause();
                }
              });
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired GoogleTicketProvider ticketProvider;

  @BeforeEach
  void setUp() {
    GoogleSignupFixtures.clean(jdbc);
    CALLS.clear();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
  }

  @AfterEach
  void tearDown() {
    GoogleSignupFixtures.clean(jdbc);
  }

  private ResultActions signup() throws Exception {
    String ticket = ticketProvider.issue(Purpose.SIGNUP, SUB, EMAIL);
    return mockMvc.perform(signupRequest(objectMapper, ticket, "홍길동", "새건설"));
  }

  // 7
  @Test
  void 이메일_미리_조회를_통과해도_UNIQUE에_걸리면_409_EMAIL_ALREADY_EXISTS이고_회사_행이_남지_않는다() throws Exception {
    // Given 같은 이메일의 회원이 이미 있지만 미리 조회는 늘 없음
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, ?, 'hash', '홍길동', 'OWNER', 'ACTIVE')",
        EMAIL);

    // When
    ResultActions result = signup();

    // Then
    result
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("EMAIL_ALREADY_EXISTS"));
    assertThat(CALLS).contains("existsByEmail");
    assertThat(counts(jdbc))
        .containsEntry("company", 1)
        .containsEntry("member", 1)
        .containsEntry("member_oauth", 0);
  }

  // 7
  @Test
  void 구글_계정_미리_조회를_통과해도_UNIQUE에_걸리면_409_GOOGLE_ACCOUNT_CONFLICT이고_회사_회원_행이_남지_않는다()
      throws Exception {
    // Given 이메일은 다르고 같은 구글 계정이 이미 이어졌지만 미리 조회는 늘 없음
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'other@company.com', 'hash', '홍길동', 'OWNER', 'ACTIVE')");
    jdbc.update(
        "INSERT INTO member_oauth (member_id, provider, provider_user_id)"
            + " VALUES (1, 'GOOGLE', ?)",
        SUB);

    // When
    ResultActions result = signup();

    // Then
    result
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("GOOGLE_ACCOUNT_CONFLICT"));
    assertThat(CALLS).contains("existsByGoogleSub");
    assertThat(counts(jdbc))
        .containsEntry("company", 1)
        .containsEntry("member", 1)
        .containsEntry("member_oauth", 1)
        .containsEntry("refresh_token", 0);
  }
}
