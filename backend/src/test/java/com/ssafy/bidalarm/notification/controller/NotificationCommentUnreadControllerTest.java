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

/** FR-BID-01.22 GET /api/notifications/unread-count 응답에 commentUnreadCount 연결. */
@SpringBootTest
@AutoConfigureMockMvc
class NotificationCommentUnreadControllerTest {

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

  // 5
  @Test
  void 응답_data에_unreadCount와_commentUnreadCount가_둘_다_숫자로_온다() throws Exception {
    // Given 안 읽은 COMMENT_NEW 1, WATCH_DEADLINE 1
    jdbc.update(
        "INSERT INTO notification (member_id, type, target_key, link_id, read_at, created_at)"
            + " VALUES (1, 'COMMENT_NEW', 'C-1', 'C', NULL, '2026-12-07 09:00:00')");
    jdbc.update(
        "INSERT INTO notification (member_id, type, target_key, link_id, read_at, created_at)"
            + " VALUES (1, 'WATCH_DEADLINE', 'W-1', 'W', NULL, '2026-12-07 09:00:00')");
    String bearer = "Bearer " + accessTokenProvider.issue(1, 10, "OWNER").token();

    // When / Then
    mockMvc
        .perform(get("/api/notifications/unread-count").header("Authorization", bearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.unreadCount").value(2))
        .andExpect(jsonPath("$.data.commentUnreadCount").value(1));
  }
}
