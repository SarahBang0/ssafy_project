package com.ssafy.bidalarm.member.controller;

import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.KST;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.T1200;
import static com.ssafy.bidalarm.member.controller.GoogleSignupFixtures.counts;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.NaverTicketProvider;
import com.ssafy.bidalarm.global.auth.NaverTicketProvider.Purpose;
import com.ssafy.bidalarm.member.mapper.MemberOauthMapper;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.util.List;
import java.util.Map;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-USER-10.13 케이스 8: 미리 조회는 지나가고 저장 때 UNIQUE에 걸려도 409이고 company가 남지 않는다. 미리 조회 existsByNaverId가
 * 항상 false를 돌려주게 가로채 UNIQUE 경로를 만든다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class NaverSignupRollbackTest {

  @TestConfiguration
  static class SkipPrecheckConfig {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(T1200, KST);
    }

    @Bean
    @Primary
    MemberOauthMapper precheckSkippingMapper(
        @Qualifier("memberOauthMapper") MemberOauthMapper real) {
      return (MemberOauthMapper)
          Proxy.newProxyInstance(
              MemberOauthMapper.class.getClassLoader(),
              new Class<?>[] {MemberOauthMapper.class},
              (proxy, method, args) -> {
                if (method.getName().equals("existsByNaverId")) {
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
  @Autowired NaverTicketProvider ticketProvider;

  @BeforeEach
  void setUp() {
    GoogleSignupFixtures.clean(jdbc);
  }

  @AfterEach
  void tearDown() {
    GoogleSignupFixtures.clean(jdbc);
  }

  // 8
  @Test
  void 저장_때_네이버_UNIQUE에_걸리면_409_NAVER_ACCOUNT_CONFLICT이고_company_행이_남지_않는다() throws Exception {
    // Given 다른 회원에 같은 네이버 id가 이미 이어져 있다
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'other@company.com', 'hash', '홍길동', 'OWNER', 'ACTIVE')");
    jdbc.update(
        "INSERT INTO member_oauth (member_id, provider, provider_user_id)"
            + " VALUES (1, 'NAVER', 'naver-new-1')");
    Map<String, Integer> before = counts(jdbc);
    String ticket = ticketProvider.issue(Purpose.SIGNUP, "naver-new-1", "newbie@naver.com");
    String body =
        objectMapper.writeValueAsString(
            Map.of("ticket", ticket, "name", "홍길동", "companyName", "새건설"));

    // When
    ResultActions result =
        mockMvc.perform(
            post("/api/auth/naver/signup").contentType(MediaType.APPLICATION_JSON).content(body));

    // Then
    result
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error.code").value("NAVER_ACCOUNT_CONFLICT"))
        .andExpect(header().doesNotExist("Set-Cookie"));
    assertThat(counts(jdbc)).isEqualTo(before);
    assertThat(List.of(counts(jdbc).get("company"))).containsExactly(1);
  }
}
