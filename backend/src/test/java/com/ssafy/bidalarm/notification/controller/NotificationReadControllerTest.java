package com.ssafy.bidalarm.notification.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** FR-NOTI-02.3 PATCH /api/notifications/{id}/read 응답 모양과 연결. 규칙은 서비스 테스트. */
@SpringBootTest
@AutoConfigureMockMvc
class NotificationReadControllerTest {

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'owner@member.test', 'x', '홍길동', 'OWNER', 'ACTIVE')");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM notification");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private String bearer() {
    return "Bearer " + accessTokenProvider.issue(1, 10, "OWNER").token();
  }

  // 1
  @Test
  void 안_읽은_내_알림을_읽으면_200과_data_null이다() throws Exception {
    // Given
    jdbc.update(
        "INSERT INTO notification (id, member_id, type, target_key, link_id, read_at, created_at)"
            + " VALUES (500, 1, 'WATCH_DEADLINE', 'A-000', 'A', NULL, '2026-12-07 09:00:00')");

    // When / Then
    mockMvc
        .perform(patch("/api/notifications/500/read").header("Authorization", bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data").doesNotExist());
  }

  // 5
  @Test
  void 숫자가_아니거나_Long을_넘는_번호는_400_INVALID_INPUT이다() throws Exception {
    // Given 로그인 회원
    // When / Then
    mockMvc
        .perform(patch("/api/notifications/abc/read").header("Authorization", bearer()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    mockMvc
        .perform(
            patch("/api/notifications/9223372036854775808/read").header("Authorization", bearer()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 6 (회귀 보호: 보안 설정이 막는다)
  @Test
  void Access_없이_부르면_401_UNAUTHORIZED다() throws Exception {
    // Given 헤더 없음
    // When / Then
    mockMvc
        .perform(patch("/api/notifications/500/read"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }
}
