package com.ssafy.bidalarm.member.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-01.1 로그인도 같은 이메일 규칙을 쓴다. H2. */
@SpringBootTest
@AutoConfigureMockMvc
class AuthLoginEmailRuleTest {

  private static final String PASSWORD = "Passw0rd!";

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired PasswordEncoder encoder;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'a@b.com', ?, '홍길동', 'OWNER', 'ACTIVE')",
        encoder.encode(PASSWORD));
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

  private ResultActions login(String email) throws Exception {
    return mockMvc.perform(
        post("/api/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(
                objectMapper.writeValueAsString(Map.of("email", email, "password", PASSWORD))));
  }

  // 10
  @Test
  void 앞뒤_공백과_대문자가_있는_이메일로_로그인하면_200이다() throws Exception {
    // Given DB에 a@b.com 회원
    // When
    ResultActions result = login(" A@B.com ");

    // Then
    result.andExpect(status().isOk());
  }

  // 10
  @Test
  void 정규화_뒤_101자_이메일로_로그인하면_400_INVALID_INPUT이다() throws Exception {
    // Given DB에 a@b.com 회원, 101자 이메일
    String email = "a@" + "b".repeat(63) + "." + "c".repeat(35);

    // When
    ResultActions result = login(email);

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }
}
