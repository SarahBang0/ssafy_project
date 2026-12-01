package com.ssafy.bidalarm.member.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-USER-01.2 이메일 중복 확인 API. H2 + 고정 시계(KST 2026-12-01 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class EmailCheckTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String INVALID_MESSAGE = "이메일 형식이 올바르지 않아요";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-01T01:00:00Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;

  @Value("${auth.jwt.secret}")
  String secret;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "a@b.com", "ACTIVE");
    insertMember(2, "gone@b.com", "INACTIVE");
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

  private void insertMember(long id, String email, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, 10, ?, 'unused-hash', '홍길동', 'OWNER', ?)",
        id,
        email,
        status);
  }

  private ResultActions check(String email) throws Exception {
    return mockMvc.perform(get("/api/auth/email-check").param("email", email));
  }

  private void 응답은_400_INVALID_INPUT(ResultActions r) throws Exception {
    r.andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
        .andExpect(jsonPath("$.error.message").value(INVALID_MESSAGE))
        .andExpect(jsonPath("$.data.available").doesNotExist());
  }

  // 1
  @Test
  void 없는_이메일이면_Access_없이도_200이고_available이_true다() throws Exception {
    // Given 없는 이메일
    // When
    ResultActions result = check("new@b.com");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.available").value(true));
  }

  // 2
  @Test
  void 이미_있는_이메일이면_200이고_available이_false다() throws Exception {
    // When
    ResultActions result = check("a@b.com");

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.available").value(false));
  }

  // 3
  @Test
  void 앞뒤_공백과_대문자가_섞여도_정규화해서_false다() throws Exception {
    // When
    ResultActions result = check(" A@B.COM");

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.available").value(false));
  }

  // 4
  @Test
  void INACTIVE_회원의_이메일도_available이_false다() throws Exception {
    // When
    ResultActions result = check("gone@b.com");

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.available").value(false));
  }

  // 5
  @Test
  void 이메일_파라미터가_없으면_400_INVALID_INPUT이다() throws Exception {
    // When / Then
    응답은_400_INVALID_INPUT(mockMvc.perform(get("/api/auth/email-check")));
  }

  // 6
  @Test
  void 빈_값이면_400_INVALID_INPUT이다() throws Exception {
    응답은_400_INVALID_INPUT(check(""));
  }

  // 6
  @Test
  void 형식이_틀린_값이면_400_INVALID_INPUT이다() throws Exception {
    응답은_400_INVALID_INPUT(check("abc"));
  }

  // 6
  @Test
  void 정규화_뒤_101자이면_400_INVALID_INPUT이다() throws Exception {
    // Given 로컬 파트 + "@b.com"(6자) = 101자, 형식은 유효
    String email = "a".repeat(95) + "@b.com";

    // When / Then
    응답은_400_INVALID_INPUT(check(email));
  }

  // 7
  @Test
  void 만료된_Access가_Authorization에_있어도_200이다() throws Exception {
    // Given 09:30 발급 → 10:00 정각 만료된 Access
    Clock at0930 = Clock.fixed(Instant.parse("2026-12-01T00:30:00Z"), KST);
    String expired = new AccessTokenProvider(secret, at0930).issue(1L, 10L, "OWNER").token();

    // When
    ResultActions result =
        mockMvc.perform(
            get("/api/auth/email-check")
                .param("email", "new@b.com")
                .header("Authorization", "Bearer " + expired));

    // Then
    result.andExpect(status().isOk());
  }
}
