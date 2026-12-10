package com.ssafy.bidalarm.notification.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

/** FR-NOTI-04.3 GET /api/notifications/settings 응답 모양과 연결. 규칙은 서비스 테스트. */
@SpringBootTest
@AutoConfigureMockMvc
class NotificationSettingControllerTest {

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
    jdbc.update("DELETE FROM notification_mute");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private String bearer() {
    return "Bearer " + accessTokenProvider.issue(1, 10, "OWNER").token();
  }

  // 1 (응답 모양)
  @Test
  void 설정을_부르면_200과_data_items_6개_type_enabled를_돌려준다() throws Exception {
    // Given 로그인한 회원
    // When / Then
    mockMvc
        .perform(get("/api/notifications/settings").header("Authorization", bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.items.length()").value(6))
        .andExpect(jsonPath("$.data.items[0].type").value("PRE_SPEC_BID_OPENED"))
        .andExpect(jsonPath("$.data.items[0].enabled").value(true));
  }

  // 4
  @Test
  void Access_없이_부르면_401_UNAUTHORIZED다() throws Exception {
    // Given 헤더 없음
    // When / Then
    mockMvc
        .perform(get("/api/notifications/settings"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }
}
