package com.ssafy.bidalarm.board.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
 * FR-BOARD-04.7 글 목록 GET /api/posts의 commentCount. 글과 댓글은 모두 SQL로 넣는다. H2 + 고정 시계(KST 2026-12-04
 * 10:00).
 */
@SpringBootTest
@AutoConfigureMockMvc
class PostCommentCountTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String T = "2026-12-03 10:00:00";
  private static final String DELETED_AT = "2026-12-03 12:00:00";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-04T01:00:00Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "hong@writer.test", "홍길동", "ACTIVE");
    insertMember(2, "other@member.test", "박둘째", "ACTIVE");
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

  private void insertMember(long id, String email, String name, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, 10, ?, 'x', ?, 'OWNER', ?)",
        id,
        email,
        name,
        status);
  }

  private void insertPost(
      long id, String category, String title, String content, String createdAt) {
    jdbc.update(
        "INSERT INTO post (id, member_id, category, title, content, created_at, updated_at)"
            + " VALUES (?, 1, ?, ?, ?, ?, ?)",
        id,
        category,
        title,
        content,
        createdAt,
        createdAt);
  }

  private void insertComment(
      long id,
      long postId,
      Long parentId,
      long memberId,
      String content,
      String createdAt,
      String deletedAt) {
    jdbc.update(
        "INSERT INTO comment (id, post_id, parent_id, member_id, content, deleted_at, created_at,"
            + " updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
        id,
        postId,
        parentId,
        memberId,
        content,
        deletedAt,
        createdAt,
        createdAt);
  }

  private void comment(long id, long postId, Long parentId, long memberId, String createdAt) {
    insertComment(id, postId, parentId, memberId, "댓글 " + id, createdAt, null);
  }

  private void deleted(long id, long postId, Long parentId, long memberId, String createdAt) {
    insertComment(id, postId, parentId, memberId, "지운 댓글 " + id, createdAt, DELETED_AT);
  }

  private ResultActions list(String... params) throws Exception {
    MockHttpServletRequestBuilder request = get("/api/posts");
    for (int i = 0; i < params.length; i += 2) {
      request.param(params[i], params[i + 1]);
    }
    return mockMvc.perform(request);
  }

  private JsonNode data(ResultActions r) throws Exception {
    return objectMapper.readTree(r.andReturn().getResponse().getContentAsString()).path("data");
  }

  /** 목록의 글 번호 → commentCount. commentCount 키가 숫자로 없으면 실패한다. */
  private Map<Long, Long> counts(JsonNode data) {
    Map<Long, Long> counts = new LinkedHashMap<>();
    for (JsonNode item : data.path("items")) {
      long postId = item.path("postId").asLong();
      assertThat(item.has("commentCount")).as("글 " + postId + "에 commentCount 키가 있다").isTrue();
      assertThat(item.path("commentCount").isIntegralNumber())
          .as("글 " + postId + "의 commentCount가 숫자다")
          .isTrue();
      counts.put(postId, item.path("commentCount").asLong());
    }
    return counts;
  }

  private List<Long> postIds(JsonNode data) {
    List<Long> ids = new ArrayList<>();
    data.path("items").forEach(item -> ids.add(item.path("postId").asLong()));
    return ids;
  }

  private long commentListCount(long postId) throws Exception {
    ResultActions result = mockMvc.perform(get("/api/posts/" + postId + "/comments"));
    result.andExpect(status().isOk());
    return data(result).path("commentCount").asLong(-1);
  }

  // 1
  @Test
  void 글마다_지운_댓글을_뺀_댓글과_답글_수가_commentCount로_나오고_댓글_목록의_수와_같다() throws Exception {
    // Given 글 1: 댓글 없음
    insertPost(1, "FREE", "댓글 없는 글", "본문", "2026-12-03 10:01:00");
    // 글 2: 댓글 2개(하나는 탈퇴한 회원 2가 씀)와 답글 1개
    insertPost(2, "FREE", "댓글 있는 글", "본문", "2026-12-03 10:02:00");
    comment(21, 2, null, 1, T);
    comment(22, 2, null, 2, T);
    comment(23, 2, 21L, 1, T);
    // 글 3: 지운 댓글 아래 답글 2개(하나는 지움)
    insertPost(3, "FREE", "지운 댓글 아래 답글", "본문", "2026-12-03 10:03:00");
    deleted(31, 3, null, 1, T);
    comment(32, 3, 31L, 1, T);
    deleted(33, 3, 31L, 1, T);
    // 글 4: 지운 댓글만
    insertPost(4, "FREE", "지운 댓글만", "본문", "2026-12-03 10:04:00");
    deleted(41, 4, null, 1, T);
    jdbc.update("UPDATE member SET status = 'INACTIVE' WHERE id = 2");

    // When
    ResultActions result = list();

    // Then
    result.andExpect(status().isOk());
    Map<Long, Long> counts = counts(data(result));
    assertThat(counts).containsEntry(1L, 0L).containsEntry(2L, 3L);
    assertThat(counts).containsEntry(3L, 1L).containsEntry(4L, 0L).hasSize(4);
    for (long postId : List.of(1L, 2L, 3L, 4L)) {
      assertThat(counts.get(postId)).isEqualTo(commentListCount(postId));
    }
  }

  // 2
  @Test
  void 오래된_글에_댓글이_많고_방금_쓴_댓글도_있어도_글은_한_번씩만_나오고_쪽과_순서가_그대로다() throws Exception {
    // Given 글 3(최신)은 댓글 2개, 글 2는 1개, 가장 오래된 글 1은 3개이고 댓글은 모두 세 글보다 늦다
    insertPost(1, "FREE", "가장 오래된 글", "본문", "2026-12-03 08:00:00");
    insertPost(2, "FREE", "가운데 글", "본문", "2026-12-03 09:00:00");
    insertPost(3, "FREE", "가장 최신 글", "본문", "2026-12-03 10:00:00");
    comment(11, 1, null, 1, "2026-12-03 11:00:00");
    comment(12, 1, null, 2, "2026-12-03 12:00:00");
    comment(13, 1, null, 1, "2026-12-04 09:59:00");
    comment(21, 2, null, 1, "2026-12-03 11:30:00");
    comment(31, 3, null, 1, "2026-12-03 11:10:00");
    comment(32, 3, 31L, 2, "2026-12-03 11:20:00");

    // When
    ResultActions page1 = list("size", "2", "page", "1");
    ResultActions page2 = list("size", "2", "page", "2");

    // Then
    page1.andExpect(status().isOk());
    page2.andExpect(status().isOk());
    JsonNode data1 = data(page1);
    JsonNode data2 = data(page2);
    assertThat(data1.path("totalCount").asLong(-1)).isEqualTo(3L);
    assertThat(data2.path("totalCount").asLong(-1)).isEqualTo(3L);
    assertThat(postIds(data1)).containsExactly(3L, 2L);
    assertThat(postIds(data2)).containsExactly(1L);
    assertThat(counts(data1)).containsEntry(3L, 2L).containsEntry(2L, 1L);
    assertThat(counts(data2)).containsEntry(1L, 3L);
  }

  // 3
  @Test
  void category와_keyword를_함께_써도_맞는_글만_나오고_댓글에만_있는_낱말은_글을_찾지_못하며_수가_맞다() throws Exception {
    // Given 글 1: category·keyword 모두 맞고 댓글 2개
    insertPost(1, "QUESTION", "입찰 자격 질문", "본문", "2026-12-03 10:01:00");
    comment(11, 1, null, 1, T);
    comment(12, 1, null, 2, T);
    // 글 2: category만 맞고 낱말은 댓글에만 있다
    insertPost(2, "QUESTION", "다른 질문", "본문", "2026-12-03 10:02:00");
    insertComment(21, 2, null, 1, "입찰 이야기가 댓글에만 있다", T, null);
    // 글 3: 낱말은 맞지만 category가 다르다
    insertPost(3, "FREE", "입찰 자유 글", "본문", "2026-12-03 10:03:00");
    comment(31, 3, null, 1, T);

    // When
    ResultActions result = list("category", "QUESTION", "keyword", "입찰");

    // Then
    result.andExpect(status().isOk());
    JsonNode data = data(result);
    assertThat(data.path("totalCount").asLong(-1)).isEqualTo(1L);
    assertThat(postIds(data)).containsExactly(1L);
    assertThat(counts(data)).containsEntry(1L, 2L);
  }
}
