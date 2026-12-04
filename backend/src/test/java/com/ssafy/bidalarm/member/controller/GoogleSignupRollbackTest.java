package com.ssafy.bidalarm.member.controller;

import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.EMAIL;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.KST;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.SUB;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.T1200;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.counts;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.signupRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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

/** FR-USER-10.3 저장 실패 시 되돌림 (케이스 8). 실패는 UNIQUE가 아닌 일반 예외로 흉내 낸다. */
@SpringBootTest
@AutoConfigureMockMvc
class GoogleSignupRollbackTest {

  private static final List<String> CALLS = new CopyOnWriteArrayList<>();

  /** 실패시킬 메서드 이름 ("insertGoogle" 또는 "insertRefreshToken"). */
  private static volatile String failing;

  @TestConfiguration
  static class FailingMapperConfig {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(T1200, KST);
    }

    @Bean
    @Primary
    MemberMapper failingMemberMapper(@Qualifier("memberMapper") MemberMapper real) {
      return (MemberMapper)
          Proxy.newProxyInstance(
              MemberMapper.class.getClassLoader(),
              new Class<?>[] {MemberMapper.class},
              (proxy, method, args) -> {
                if (method.getName().equals("insertRefreshToken")) {
                  CALLS.add("insertRefreshToken");
                  if ("insertRefreshToken".equals(failing)) {
                    throw new IllegalStateException("Refresh 발급 실패 흉내");
                  }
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
    MemberOauthMapper failingMemberOauthMapper(
        @Qualifier("memberOauthMapper") MemberOauthMapper real) {
      return (MemberOauthMapper)
          Proxy.newProxyInstance(
              MemberOauthMapper.class.getClassLoader(),
              new Class<?>[] {MemberOauthMapper.class},
              (proxy, method, args) -> {
                if (method.getName().equals("insertGoogle")) {
                  CALLS.add("insertGoogle");
                  if ("insertGoogle".equals(failing)) {
                    throw new IllegalStateException("member_oauth 저장 실패 흉내");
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

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired GoogleTicketProvider ticketProvider;

  @BeforeEach
  void setUp() {
    GoogleSignupFixtures.clean(jdbc);
    CALLS.clear();
    failing = null;
  }

  @AfterEach
  void tearDown() {
    failing = null;
    GoogleSignupFixtures.clean(jdbc);
  }

  private ResultActions signup() throws Exception {
    String ticket = ticketProvider.issue(Purpose.SIGNUP, SUB, EMAIL);
    return mockMvc.perform(signupRequest(objectMapper, ticket, "홍길동", "새건설"));
  }

  // 8
  @Test
  void member_oauth_저장이_UNIQUE가_아닌_이유로_실패하면_500이고_company_member_member_oauth가_모두_없다()
      throws Exception {
    // Given
    failing = "insertGoogle";

    // When
    ResultActions result = signup();

    // Then 정말 저장 단계까지 갔어야 롤백을 확인한 것이다
    result
        .andExpect(status().isInternalServerError())
        .andExpect(header().doesNotExist("Set-Cookie"));
    assertThat(CALLS).contains("insertGoogle");
    assertThat(counts(jdbc))
        .containsEntry("company", 0)
        .containsEntry("member", 0)
        .containsEntry("member_oauth", 0)
        .containsEntry("refresh_token", 0);
  }

  // 8
  @Test
  void 저장은_됐고_Refresh_발급이_실패하면_500이고_company_member_member_oauth는_남는다() throws Exception {
    // Given 토큰 발급은 커밋 뒤라 저장은 되돌려지지 않는다 (01 정한 것 9번)
    failing = "insertRefreshToken";

    // When
    ResultActions result = signup();

    // Then
    result
        .andExpect(status().isInternalServerError())
        .andExpect(header().doesNotExist("Set-Cookie"));
    assertThat(CALLS).contains("insertRefreshToken");
    assertThat(counts(jdbc))
        .containsEntry("company", 1)
        .containsEntry("member", 1)
        .containsEntry("member_oauth", 1)
        .containsEntry("refresh_token", 0);
  }
}
