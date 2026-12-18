package com.ssafy.bidalarm.board.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FR-MYPAGE-02.2 내 댓글 목록 GET /api/members/me/comments. H2 + 고정 시계(KST 2026-12-18 10:00). 케이스 번호는
 * 승인된 표(1~6).
 */
@SpringBootTest
@AutoConfigureMockMvc
class MyCommentsTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final long ME = 1; // 로그인한 회원 (회사 10)
  private static final long COLLEAGUE = 2; // 같은 회사 동료
  private static final long STRANGER = 3; // 다른 회사 회원
  private static final long POST_ID = 12;
  private static final String T = "2026-12-17 10:00:00";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-18T01:00:00Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update("INSERT INTO company (id, name) VALUES (20, '라마바설비')");
    insertMember(1, 10, "me@member.test", "홍길동");
    insertMember(2, 10, "colleague@member.test", "박동료");
    insertMember(3, 20, "stranger@member.test", "최타사");
    jdbc.update(
        "INSERT INTO post (id, member_id, category, title, content, created_at, updated_at)"
            + " VALUES (?, 2, 'QUESTION', '협상 계약 제안서 분량 질문', '본문입니다', ?, ?)",
        POST_ID,
        T,
        T);
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM comment");
    jdbc.update("DELETE FROM post");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertMember(long id, long companyId, String email, String name) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, 'x', ?, 'OWNER', 'ACTIVE')",
        id,
        companyId,
        email,
        name);
  }

  private void insertComment(
      long id,
      Long parentId,
      long memberId,
      String content,
      String deletedAt,
      String createdAt,
      String updatedAt) {
    jdbc.update(
        "INSERT INTO comment (id, post_id, parent_id, member_id, content, deleted_at, created_at,"
            + " updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
        id,
        POST_ID,
        parentId,
        memberId,
        content,
        deletedAt,
        createdAt,
        updatedAt);
  }

  private void insertComment(long id, Long parentId, long memberId, String content, String at) {
    insertComment(id, parentId, memberId, content, null, at, at);
  }

  private void insertMyComments(int count) {
    for (int i = 1; i <= count; i++) {
      insertComment(i, null, ME, "댓글" + i, "2026-12-17 10:%02d:00".formatted(i));
    }
  }

  private String access(long memberId, long companyId) {
    return accessTokenProvider.issue(memberId, companyId, "OWNER").token();
  }

  private ResultActions mine(String accessToken, String... params) throws Exception {
    MockHttpServletRequestBuilder request = get("/api/members/me/comments");
    for (int i = 0; i < params.length; i += 2) {
      request.param(params[i], params[i + 1]);
    }
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  private JsonNode data(ResultActions result) throws Exception {
    return objectMapper
        .readTree(result.andReturn().getResponse().getContentAsString())
        .path("data");
  }

  private List<Long> commentIds(JsonNode data) {
    List<Long> ids = new ArrayList<>();
    data.path("items").forEach(item -> ids.add(item.path("commentId").asLong()));
    return ids;
  }

  private List<String> keys(JsonNode node) {
    List<String> keys = new ArrayList<>();
    node.fieldNames().forEachRemaining(keys::add);
    return keys;
  }

  // 1
  @Test
  void 내_댓글과_답글만_최신순으로_나오고_같은_초면_번호가_큰_것이_먼저이며_totalCount도_같다() throws Exception {
    // Given 내 댓글 1, 동료 댓글 2, 내 답글 3(1번의 답글), 남의 댓글 4, 내 댓글 5(3번과 같은 초)
    insertComment(1, null, ME, "내 댓글", "2026-12-17 10:00:00");
    insertComment(2, null, COLLEAGUE, "동료 댓글", "2026-12-17 10:05:00");
    insertComment(3, 1L, ME, "내 답글", "2026-12-17 10:10:00");
    insertComment(4, null, STRANGER, "남의 댓글", "2026-12-17 10:20:00");
    insertComment(5, null, ME, "같은 초 내 댓글", "2026-12-17 10:10:00");

    // When
    ResultActions result = mine(access(ME, 10));

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
    assertThat(commentIds(data(result))).containsExactly(5L, 3L, 1L);
    assertThat(data(result).path("totalCount").asLong()).isEqualTo(3);
  }

  // 2
  @Test
  void 한_줄은_키_6개이고_값이_맞으며_시각은_KST이고_글_제목은_지금_제목이다() throws Exception {
    // Given 내 댓글 하나, 그 뒤 글 제목을 바꿈
    insertComment(
        31, null, ME, "저희는 50쪽 안쪽으로 냈습니다", null, "2026-12-17 10:00:00", "2026-12-17 11:30:00");
    jdbc.update("UPDATE post SET title = '바뀐 글 제목' WHERE id = ?", POST_ID);

    // When
    JsonNode item = data(mine(access(ME, 10))).path("items").get(0);

    // Then
    assertThat(keys(item))
        .containsExactlyInAnyOrder(
            "commentId", "postId", "postTitle", "summaryLine", "createdAt", "updatedAt");
    assertThat(item.path("commentId").asLong()).isEqualTo(31);
    assertThat(item.path("postId").asLong()).isEqualTo(POST_ID);
    assertThat(item.path("postTitle").asText()).isEqualTo("바뀐 글 제목");
    assertThat(item.path("summaryLine").asText()).isEqualTo("저희는 50쪽 안쪽으로 냈습니다");
    assertThat(item.path("createdAt").asText()).isEqualTo("2026-12-17T10:00:00+09:00");
    assertThat(item.path("updatedAt").asText()).isEqualTo("2026-12-17T11:30:00+09:00");
  }

  // 3
  @Test
  void 내가_지운_댓글은_빠지고_부모가_지워진_내_답글은_나오며_totalCount도_같다() throws Exception {
    // Given 동료가 지운 부모 댓글 1, 그 아래 내 답글 2, 내가 지운 내 댓글 3, 지우지 않은 내 댓글 4
    insertComment(1, null, COLLEAGUE, "", "2026-12-17 12:00:00", "2026-12-17 10:00:00", T);
    insertComment(2, 1L, ME, "남은 내 답글", "2026-12-17 10:01:00");
    insertComment(3, null, ME, "", "2026-12-17 12:00:00", "2026-12-17 10:02:00", T);
    insertComment(4, null, ME, "남은 내 댓글", "2026-12-17 10:03:00");

    // When
    ResultActions result = mine(access(ME, 10));

    // Then
    result.andExpect(status().isOk());
    assertThat(commentIds(data(result))).containsExactly(4L, 2L);
    assertThat(data(result).path("totalCount").asLong()).isEqualTo(2);
  }

  // 4
  @Test
  void 줄바꿈이_있는_긴_댓글은_한_줄로_만든_뒤_앞_60자에_말줄임표를_붙인다() throws Exception {
    // Given 한 줄로 만들면 정확히 61자(가 30 + 공백 + 나 30)
    String content = "가".repeat(30) + "\n" + "나".repeat(30);
    insertComment(1, null, ME, content, T);

    // When
    String line = data(mine(access(ME, 10))).path("items").get(0).path("summaryLine").asText();

    // Then
    assertThat(line).isEqualTo("가".repeat(30) + " " + "나".repeat(29) + "…");
    assertThat(line.codePointCount(0, line.length())).isEqualTo(61);
  }

  // 5
  @Test
  void 내_댓글_3개를_size_2로_나누면_2개_1개이고_totalCount는_모두_3이다() throws Exception {
    // Given
    insertMyComments(3);

    // When
    JsonNode page1 = data(mine(access(ME, 10), "size", "2", "page", "1"));
    JsonNode page2 = data(mine(access(ME, 10), "size", "2", "page", "2"));

    // Then
    assertThat(commentIds(page1)).containsExactly(3L, 2L);
    assertThat(commentIds(page2)).containsExactly(1L);
    assertThat(page1.path("totalCount").asLong()).isEqualTo(3);
    assertThat(page2.path("totalCount").asLong()).isEqualTo(3);
  }

  // 5
  @Test
  void 댓글이_없으면_200_빈_items_totalCount_0이다() throws Exception {
    // Given 남의 댓글만 있음
    insertComment(1, null, COLLEAGUE, "동료 댓글", T);

    // When
    ResultActions result = mine(access(ME, 10));

    // Then
    result.andExpect(status().isOk());
    assertThat(data(result).path("items").isArray()).isTrue();
    assertThat(data(result).path("items")).isEmpty();
    assertThat(data(result).path("totalCount").asLong()).isZero();
  }

  // 6
  @Test
  void page가_0이면_400_INVALID_INPUT이다() throws Exception {
    // When / Then
    mine(access(ME, 10), "page", "0")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 6 (회귀 보호: 비로그인 401은 보안 설정만으로 이미 통과한다)
  @Test
  void 로그인하지_않으면_401_UNAUTHORIZED이다() throws Exception {
    // When / Then
    mine(null)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 6
  @Test
  void 탈퇴한_회원의_남은_Access는_401_UNAUTHORIZED이다() throws Exception {
    // Given 발급 뒤 탈퇴
    String remaining = access(ME, 10);
    jdbc.update("UPDATE member SET status = 'INACTIVE' WHERE id = 1");

    // When / Then
    mine(remaining)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }
}
