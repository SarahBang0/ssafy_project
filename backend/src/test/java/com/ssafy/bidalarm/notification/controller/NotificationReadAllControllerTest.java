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

/** FR-NOTI-02.4 PATCH /api/notifications/read-all 응답 모양과 연결. 규칙은 서비스 테스트. */
@SpringBootTest
@AutoConfigureMockMvc
class NotificationReadAllControllerTest {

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

  // 5
  @Test
  void 안_읽은_내_알림이_있으면_200과_updatedCount_1이다() throws Exception {
    // Given
    jdbc.update(
        "INSERT INTO notification (id, member_id, type, target_key, link_id, read_at, created_at)"
            + " VALUES (500, 1, 'WATCH_DEADLINE', 'A-000', 'A', NULL, '2026-12-07 09:00:00')");

    // When / Then
    mockMvc
        .perform(patch("/api/notifications/read-all").header("Authorization", bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.updatedCount").value(1));
  }

  // 6 (회귀 보호: 보안 설정이 막는다)
  @Test
  void Access_없이_부르면_401_UNAUTHORIZED다() throws Exception {
    // Given 헤더 없음
    // When / Then
    mockMvc
        .perform(patch("/api/notifications/read-all"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }
}
