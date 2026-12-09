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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** FR-NOTI-02.7 GET /api/notifications 의 종류 묶음 거르기 group. */
@SpringBootTest
@AutoConfigureMockMvc
class NotificationGroupFilterTest {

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
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (2, 10, 'other@member.test', 'x', '김철수', 'MEMBER', 'ACTIVE')");
    // 회원 A: 공고 5종류 1개씩 (12/01~12/05), 댓글 2개 (12/06, 12/07)
    insert(1, "WATCH_DEADLINE", "k1", "2026-12-01 09:00:00");
    insert(1, "WATCH_CHANGED", "k2", "2026-12-02 09:00:00");
    insert(1, "WATCH_CANCELED", "k3", "2026-12-03 09:00:00");
    insert(1, "PRE_SPEC_BID_OPENED", "k4", "2026-12-04 09:00:00");
    insert(1, "MATCH_NEW", "k5", "2026-12-05 09:00:00");
    insert(1, "COMMENT_NEW", "k6", "2026-12-06 09:00:00");
    insert(1, "COMMENT_NEW", "k7", "2026-12-07 09:00:00");
    // 회원 B: 댓글 1개
    insert(2, "COMMENT_NEW", "k8", "2026-12-07 08:00:00");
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

  private void insert(long memberId, String type, String targetKey, String createdAt) {
    jdbc.update(
        "INSERT INTO notification (member_id, type, target_key, link_id, read_at, created_at)"
            + " VALUES (?, ?, ?, '1', NULL, ?)",
        memberId,
        type,
        targetKey,
        createdAt);
  }

  private String bearer() {
    return "Bearer " + accessTokenProvider.issue(1, 10, "OWNER").token();
  }

  private JsonNode data(String query) throws Exception {
    String body =
        mockMvc
            .perform(get("/api/notifications" + query).header("Authorization", bearer()))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return objectMapper.readTree(body).path("data");
  }

  private List<String> types(JsonNode data) {
    List<String> types = new ArrayList<>();
    data.path("items").forEach(item -> types.add(item.path("type").asText()));
    return types;
  }

  // 1
  @Test
  void group이_BID이면_공고_5종류만_최신순으로_나온다() throws Exception {
    // Given 회원 A 알림 7개
    // When
    JsonNode data = data("?group=BID");

    // Then
    assertThat(types(data))
        .containsExactly(
            "MATCH_NEW",
            "PRE_SPEC_BID_OPENED",
            "WATCH_CANCELED",
            "WATCH_CHANGED",
            "WATCH_DEADLINE");
    assertThat(data.path("totalCount").asInt()).isEqualTo(5);
  }

  // 2
  @Test
  void group이_COMMUNITY이면_내_COMMENT_NEW만_나온다() throws Exception {
    // Given 회원 A 댓글 2개, 회원 B 댓글 1개
    // When
    JsonNode data = data("?group=COMMUNITY");

    // Then
    assertThat(types(data)).containsExactly("COMMENT_NEW", "COMMENT_NEW");
    assertThat(data.path("totalCount").asInt()).isEqualTo(2);
  }

  // 3
  @Test
  void group_BID의_3쪽_size2는_1건이고_totalCount는_거른_결과_5다() throws Exception {
    // Given 공고 묶음 5건
    // When
    JsonNode data = data("?group=BID&page=3&size=2");

    // Then
    assertThat(data.path("items")).hasSize(1);
    assertThat(data.path("totalCount").asInt()).isEqualTo(5);
  }

  // 4 (회귀 보호: 처음부터 통과 예상)
  @Test
  void group이_없으면_내_알림_7건_전체가_나온다() throws Exception {
    // Given 회원 A 알림 7개
    // When
    JsonNode data = data("");

    // Then
    assertThat(data.path("items")).hasSize(7);
    assertThat(data.path("totalCount").asInt()).isEqualTo(7);
  }

  // 5
  @ParameterizedTest
  @ValueSource(
      strings = {
        "?group=foo",
        "?group=",
        "?group=bid",
        "?group=%20BID",
        "?group=BID&group=COMMUNITY",
        "?group=BID,COMMUNITY"
      })
  void 허용되지_않는_group_값은_400_INVALID_INPUT이다(String query) throws Exception {
    // Given 로그인한 회원
    // When / Then
    mockMvc
        .perform(get("/api/notifications" + query).header("Authorization", bearer()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }
}
