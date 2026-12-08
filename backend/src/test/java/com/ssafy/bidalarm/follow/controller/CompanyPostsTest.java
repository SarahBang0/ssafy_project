package com.ssafy.bidalarm.follow.controller;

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
import org.springframework.beans.factory.annotation.Value;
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
 * FR-FOLLOW-01.10 회사 작성 글 GET /api/companies/{companyId}/posts. H2 + 고정 시계(KST 2026-12-08 12:00).
 */
@SpringBootTest
@AutoConfigureMockMvc
class CompanyPostsTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final long A = 20; // 글을 조회하는 회사
  private static final long OTHER = 10; // 다른 회사
  private static final long DORMANT = 30; // 회원이 모두 탈퇴한 회사
  private static final String T = "2026-12-03 10:00:00";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-08T03:00:00Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;

  @Value("${auth.jwt.secret}")
  String secret;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update("INSERT INTO company (id, name) VALUES (20, '라마바설비')");
    jdbc.update("INSERT INTO company (id, name) VALUES (30, '사아자전기')");
    insertMember(1, OTHER, "other@member.test", "홍길동", "ACTIVE");
    insertMember(2, A, "a1@member.test", "김하나", "ACTIVE");
    insertMember(3, A, "a2@member.test", "이둘", "ACTIVE");
    insertMember(4, A, "gone@member.test", "박탈퇴", "INACTIVE");
    insertMember(5, DORMANT, "dormant@member.test", "정휴면", "INACTIVE");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM comment");
    jdbc.update("DELETE FROM post");
    jdbc.update("DELETE FROM follow");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertMember(long id, long companyId, String email, String name, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, 'x', ?, 'OWNER', ?)",
        id,
        companyId,
        email,
        name,
        status);
  }

  private void insertPost(long id, long memberId, String category, String title, String at) {
    jdbc.update(
        "INSERT INTO post (id, member_id, category, title, content, created_at, updated_at)"
            + " VALUES (?, ?, ?, ?, '본문입니다', ?, ?)",
        id,
        memberId,
        category,
        title,
        at,
        at);
  }

  private void insertComment(long id, long postId, boolean deleted) {
    jdbc.update(
        "INSERT INTO comment (id, post_id, parent_id, member_id, content, deleted_at, created_at,"
            + " updated_at) VALUES (?, ?, NULL, 1, ?, ?, ?, ?)",
        id,
        postId,
        deleted ? "" : "댓글",
        deleted ? "2026-12-04 09:00:00" : null,
        T,
        T);
  }

  private void insertPosts(int count) {
    for (int i = 1; i <= count; i++) {
      insertPost(i, 2, "FREE", "글" + i, "2026-12-03 10:%02d:00".formatted(i));
    }
  }

  private String access(long memberId, long companyId) {
    return accessTokenProvider.issue(memberId, companyId, "OWNER").token();
  }

  private ResultActions posts(String companyId, String accessToken, String... params)
      throws Exception {
    MockHttpServletRequestBuilder request = get("/api/companies/" + companyId + "/posts");
    for (int i = 0; i < params.length; i += 2) {
      request.param(params[i], params[i + 1]);
    }
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  private ResultActions posts(long companyId, String... params) throws Exception {
    return posts(String.valueOf(companyId), null, params);
  }

  private JsonNode data(ResultActions result) throws Exception {
    return objectMapper
        .readTree(result.andReturn().getResponse().getContentAsString())
        .path("data");
  }

  // 1
  @Test
  void 그_회사_ACTIVE_회원이_쓴_글만_최신순으로_오고_줄_키는_5개다() throws Exception {
    // Given A의 ACTIVE 둘이 쓴 글 3개(1·2번은 같은 시각), 탈퇴 회원 글, 다른 회사 글
    insertPost(1, 2, "FREE", "첫째 글", "2026-12-03 10:00:00");
    insertPost(2, 3, "QUESTION", "둘째 글", "2026-12-03 10:00:00");
    insertPost(3, 2, "FREE", "셋째 글", "2026-12-02 10:00:00");
    insertPost(4, 4, "FREE", "탈퇴 회원 글", "2026-12-05 10:00:00");
    insertPost(5, 1, "FREE", "다른 회사 글", "2026-12-06 10:00:00");

    // When
    ResultActions result = posts(A);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
    JsonNode items = data(result).path("items");
    assertThat(items.size()).isEqualTo(3);
    // totalCount도 같은 조건(ACTIVE · 그 회사)으로 센다 (#983 예진 리뷰 참고 1)
    assertThat(data(result).path("totalCount").asLong()).isEqualTo(3);
    assertThat(items.get(0).path("postId").asLong()).isEqualTo(2);
    assertThat(items.get(1).path("postId").asLong()).isEqualTo(1);
    assertThat(items.get(2).path("postId").asLong()).isEqualTo(3);
    assertThat(items.get(0).path("category").asText()).isEqualTo("QUESTION");
    assertThat(items.get(0).path("title").asText()).isEqualTo("둘째 글");
    assertThat(items.get(0).path("createdAt").asText()).isEqualTo("2026-12-03T10:00:00+09:00");
    List<String> keys = new ArrayList<>();
    items.get(0).fieldNames().forEachRemaining(keys::add);
    assertThat(keys)
        .containsExactlyInAnyOrder("postId", "category", "title", "createdAt", "commentCount");
  }

  // 2
  @Test
  void commentCount는_지운_댓글을_빼고_게시판_글_목록과_같다() throws Exception {
    // Given 댓글 2개 + 지운 댓글 1개
    insertPost(1, 2, "FREE", "댓글 있는 글", T);
    insertComment(1, 1, false);
    insertComment(2, 1, false);
    insertComment(3, 1, true);

    // When
    JsonNode mine = data(posts(A)).path("items").get(0);
    JsonNode board = data(mockMvc.perform(get("/api/posts"))).path("items").get(0);

    // Then
    assertThat(mine.path("commentCount").asInt()).isEqualTo(2);
    assertThat(mine.path("commentCount").asInt()).isEqualTo(board.path("commentCount").asInt());
  }

  // 3
  @Test
  void 글이_없으면_200_빈_items_totalCount_0이다() throws Exception {
    // When
    ResultActions result = posts(A);

    // Then
    result.andExpect(status().isOk());
    JsonNode data = data(result);
    assertThat(data.path("items").isArray()).isTrue();
    assertThat(data.path("items")).isEmpty();
    assertThat(data.path("totalCount").asInt()).isZero();
  }

  // 4
  @Test
  void 글_25개는_기본_20개_page2는_5개_마지막_쪽_너머는_빈_items이고_totalCount는_25다() throws Exception {
    // Given
    insertPosts(25);

    // When
    JsonNode first = data(posts(A));
    JsonNode second = data(posts(A, "page", "2"));
    JsonNode beyond = data(posts(A, "page", "2147483647"));

    // Then
    assertThat(first.path("items").size()).isEqualTo(20);
    assertThat(first.path("page").asInt()).isEqualTo(1);
    assertThat(first.path("size").asInt()).isEqualTo(20);
    assertThat(first.path("totalCount").asInt()).isEqualTo(25);
    assertThat(second.path("items").size()).isEqualTo(5);
    assertThat(second.path("page").asInt()).isEqualTo(2);
    assertThat(second.path("totalCount").asInt()).isEqualTo(25);
    assertThat(beyond.path("items")).isEmpty();
    assertThat(beyond.path("page").asInt()).isEqualTo(2147483647);
    assertThat(beyond.path("size").asInt()).isEqualTo(20);
    assertThat(beyond.path("totalCount").asInt()).isEqualTo(25);
  }

  // 5
  @Test
  void page나_size가_잘못되면_400_INVALID_INPUT이다() throws Exception {
    // When / Then
    String[][] bad = {
      {"page", "0"},
      {"page", "-1"},
      {"page", "abc"},
      {"page", "2147483648"},
      {"size", "0"},
      {"size", "101"},
      {"size", "abc"}
    };
    for (String[] param : bad) {
      posts(A, param)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.success").value(false))
          .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    }
  }

  // 6
  @Test
  void size_1과_size_100과_빈_page는_200이다() throws Exception {
    // Given
    insertPosts(3);

    // When / Then
    JsonNode one = data(posts(A, "size", "1"));
    assertThat(one.path("items").size()).isEqualTo(1);
    assertThat(one.path("size").asInt()).isEqualTo(1);
    posts(A, "size", "100").andExpect(status().isOk());
    ResultActions empty = posts(A, "page", "");
    empty.andExpect(status().isOk());
    assertThat(data(empty).path("page").asInt()).isEqualTo(1);
  }

  // 7
  @Test
  void sort_oldest를_줘도_무시하고_최신순이다() throws Exception {
    // Given
    insertPost(1, 2, "FREE", "오래된 글", "2026-12-01 10:00:00");
    insertPost(2, 2, "FREE", "새 글", "2026-12-03 10:00:00");

    // When
    JsonNode items = data(posts(A, "sort", "oldest")).path("items");

    // Then
    assertThat(items.get(0).path("postId").asLong()).isEqualTo(2);
    assertThat(items.get(1).path("postId").asLong()).isEqualTo(1);
  }

  // 8
  @Test
  void 없는_회사와_모두_탈퇴한_회사는_404이고_번호가_숫자가_아니면_400이며_입력_400이_404보다_먼저다() throws Exception {
    // When / Then 404
    for (String id : new String[] {"9999", "0", "-1", String.valueOf(DORMANT)}) {
      posts(id, null)
          .andExpect(status().isNotFound())
          .andExpect(jsonPath("$.error.code").value("COMPANY_NOT_FOUND"));
    }
    // 400
    posts("abc", null)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    // 없는 회사 + page=0 → 400
    posts("9999", null, "page", "0")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 9
  @Test
  void 비로그인은_200이고_만료된_Access는_401이다() throws Exception {
    // Given 어제 발급해 이미 만료된 Access
    Clock past = Clock.fixed(Instant.parse("2026-12-07T00:30:00Z"), KST);
    String expired = new AccessTokenProvider(secret, past).issue(1L, OTHER, "OWNER").token();

    // When / Then
    posts(String.valueOf(A), null).andExpect(status().isOk());
    posts(String.valueOf(A), expired)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }
}
