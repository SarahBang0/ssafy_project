package com.ssafy.bidalarm.notification.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** FR-NOTI-02.1 GET /api/notifications 응답 모양과 연결. 규칙은 NotificationQueryServiceTest. */
@SpringBootTest
@AutoConfigureMockMvc
class NotificationListControllerTest {

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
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

  // 2
  @Test
  void 한_줄은_여섯_칸이고_read_true_false와_KST_시각이며_targetKey는_없다() throws Exception {
    // Given 읽음 1·안 읽음 1
    jdbc.update(
        "INSERT INTO notification (member_id, type, target_key, link_id, read_at, created_at)"
            + " VALUES (1, 'WATCH_DEADLINE', 'A-000', 'A', '2026-12-07 09:30:00', '2026-12-07 09:00:00')");
    jdbc.update(
        "INSERT INTO notification (member_id, type, target_key, link_id, read_at, created_at)"
            + " VALUES (1, 'WATCH_DEADLINE', 'B-000', 'B', NULL, '2026-12-06 09:00:00')");

    // When
    String body =
        mockMvc
            .perform(get("/api/notifications").header("Authorization", bearer()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andReturn()
            .getResponse()
            .getContentAsString();

    // Then
    JsonNode items = objectMapper.readTree(body).path("data").path("items");
    assertThat(items).hasSize(2);
    List<String> keys = new ArrayList<>();
    items.get(0).fieldNames().forEachRemaining(keys::add);
    assertThat(keys)
        .containsExactlyInAnyOrder("id", "type", "linkId", "title", "read", "createdAt");
    assertThat(items.get(0).path("read").asBoolean()).isTrue();
    assertThat(items.get(1).path("read").asBoolean()).isFalse();
    assertThat(items.get(0).path("createdAt").asText()).isEqualTo("2026-12-07T09:00:00+09:00");
  }

  // 5 (규칙은 서비스에서. 연결만)
  @Test
  void page가_숫자가_아니거나_size가_범위_밖이면_400_INVALID_INPUT이다() throws Exception {
    // Given 로그인한 회원
    String[][] invalid = {{"page", "abc"}, {"size", "101"}};

    // When / Then
    for (String[] param : invalid) {
      mockMvc
          .perform(
              get("/api/notifications").param(param[0], param[1]).header("Authorization", bearer()))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    }
  }

  // 8 (회귀 보호: 보안 설정이 막는다)
  @Test
  void Access_없이_부르면_401_UNAUTHORIZED다() throws Exception {
    // Given 헤더 없음
    // When / Then
    mockMvc
        .perform(get("/api/notifications"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }
}
