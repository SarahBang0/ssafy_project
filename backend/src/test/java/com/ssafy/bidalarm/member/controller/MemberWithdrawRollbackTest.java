package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.global.auth.RefreshTokenProvider;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-05.5 Refresh 삭제가 실패하면 INACTIVE 전환도 되돌려지는지. */
@SpringBootTest
@AutoConfigureMockMvc
class MemberWithdrawRollbackTest {

  @TestConfiguration
  static class FailingDeleteConfig {
    /** deleteRefreshTokensByMember만 예외, 나머지는 원래 매퍼에게 위임한다. */
    @Bean
    @Primary
    MemberMapper failingMemberMapper(@Qualifier("memberMapper") MemberMapper real) {
      return (MemberMapper)
          Proxy.newProxyInstance(
              MemberMapper.class.getClassLoader(),
              new Class<?>[] {MemberMapper.class},
              (proxy, method, args) -> {
                if (method.getName().equals("deleteRefreshTokensByMember")) {
                  throw new RuntimeException("deleteRefreshTokensByMember 실패 흉내");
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
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;
  @Autowired RefreshTokenProvider refreshTokenProvider;
  @Autowired PasswordEncoder passwordEncoder;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'kim@a.com', ?, '김철수', 'OWNER', 'ACTIVE')",
        passwordEncoder.encode("abcd1234"));
    for (String raw : new String[] {"raw-a", "raw-b"}) {
      jdbc.update(
          "INSERT INTO refresh_token (member_id, token_hash, expires_at) VALUES (1, ?, ?)",
          refreshTokenProvider.hash(raw),
          LocalDateTime.of(2099, 12, 10, 10, 0, 0));
    }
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

  // 11
  @Test
  void Refresh_삭제가_실패하면_500이고_ACTIVE_행_그대로_쿠키_없음() throws Exception {
    // Given deleteRefreshTokensByMember만 예외인 매퍼
    String token = accessTokenProvider.issue(1, 10, "OWNER").token();

    // When
    ResultActions result =
        mockMvc.perform(
            delete("/api/members/me")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"abcd1234\"}"));

    // Then
    result
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"));
    assertThat(result.andReturn().getResponse().getHeader("Set-Cookie")).isNull();
    assertThat(jdbc.queryForObject("SELECT status FROM member WHERE id = 1", String.class))
        .isEqualTo("ACTIVE");
    assertThat(
            jdbc.queryForObject(
                "SELECT withdrawn_on FROM member WHERE id = 1", java.time.LocalDate.class))
        .isNull();
    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM refresh_token WHERE member_id = 1", Integer.class))
        .isEqualTo(2);
  }
}
