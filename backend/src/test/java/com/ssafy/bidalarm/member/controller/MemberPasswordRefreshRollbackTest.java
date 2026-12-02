package com.ssafy.bidalarm.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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

/** FR-USER-05.4 새 Refresh 저장이 실패하면 비밀번호 변경·행 삭제도 함께 되돌려지는지. */
@SpringBootTest
@AutoConfigureMockMvc
class MemberPasswordRefreshRollbackTest {

  @TestConfiguration
  static class FailingInsertConfig {
    /** insertRefreshToken만 예외, 나머지는 MyBatis가 만든 원래 매퍼에게 위임한다. */
    @Bean
    @Primary
    MemberMapper failingMemberMapper(@Qualifier("memberMapper") MemberMapper real) {
      return (MemberMapper)
          Proxy.newProxyInstance(
              MemberMapper.class.getClassLoader(),
              new Class<?>[] {MemberMapper.class},
              (proxy, method, args) -> {
                if (method.getName().equals("insertRefreshToken")) {
                  throw new RuntimeException("insertRefreshToken 실패 흉내");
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

  private String originalHash;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'kim@a.com', ?, '김철수', 'OWNER', 'ACTIVE')",
        passwordEncoder.encode("abcd1234"));
    for (String raw : new String[] {"raw-refresh-device-a", "raw-refresh-device-b"}) {
      jdbc.update(
          "INSERT INTO refresh_token (member_id, token_hash, expires_at) VALUES (1, ?, ?)",
          refreshTokenProvider.hash(raw),
          LocalDateTime.of(2026, 12, 10, 10, 0, 0));
    }
    originalHash = dbHash();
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

  private String dbHash() {
    return jdbc.queryForObject("SELECT password_hash FROM member WHERE id = 1", String.class);
  }

  // 6
  @Test
  void 새_Refresh_저장이_실패하면_500이고_비밀번호와_기존_행이_그대로다() throws Exception {
    // Given insertRefreshToken만 예외인 매퍼, 김철수 행 2개
    String token = accessTokenProvider.issue(1, 10, "OWNER").token();

    // When
    ResultActions result =
        mockMvc.perform(
            patch("/api/members/me/password")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"abcd1234\",\"newPassword\":\"newpass99\"}"));

    // Then
    result
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"));
    assertThat(result.andReturn().getResponse().getHeader("Set-Cookie")).isNull();
    assertThat(dbHash()).isEqualTo(originalHash);
    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM refresh_token WHERE member_id = 1", Integer.class))
        .isEqualTo(2);
  }
}
