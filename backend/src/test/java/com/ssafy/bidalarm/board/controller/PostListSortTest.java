package com.ssafy.bidalarm.board.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.board.mapper.PostMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.session.SqlSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** FR-BOARD-02.11 글 목록 정렬 GET /api/posts?sort=. H2. */
@SpringBootTest
@AutoConfigureMockMvc
class PostListSortTest {

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired SqlSession sqlSession;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'hong@writer.test', 'x', '홍길동', 'OWNER', 'ACTIVE')");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM post");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertPost(long id, String category, String title, String createdAt) {
    jdbc.update(
        "INSERT INTO post (id, member_id, category, title, content, created_at, updated_at)"
            + " VALUES (?, 1, ?, ?, '본문', ?, ?)",
        id,
        category,
        title,
        createdAt,
        createdAt);
  }

  /** params는 이름, 값, 이름, 값 순서. 200을 확인하고 data를 돌려준다. */
  private JsonNode list(String... params) throws Exception {
    MockHttpServletRequestBuilder request = get("/api/posts");
    for (int i = 0; i < params.length; i += 2) {
      request.param(params[i], params[i + 1]);
    }
    String body =
        mockMvc
            .perform(request)
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return objectMapper.readTree(body).path("data");
  }

  private List<Long> postIds(JsonNode data) {
    List<Long> ids = new ArrayList<>();
    data.path("items").forEach(item -> ids.add(item.path("postId").asLong()));
    return ids;
  }

  // 1
  @Test
  void sort가_oldest면_오래된_글이_먼저이고_같은_초면_번호가_작은_글이_먼저다() throws Exception {
    // Given 번호 순서와 쓴 시각 순서가 다르고, 2·3번은 같은 초다
    insertPost(1, "FREE", "가장 새 글", "2026-12-03 12:00:00");
    insertPost(3, "FREE", "같은 초", "2026-12-03 11:00:00");
    insertPost(2, "FREE", "같은 초", "2026-12-03 11:00:00");
    insertPost(4, "FREE", "가장 오래된 글", "2026-12-03 10:00:00");

    // When · Then
    assertThat(postIds(list("sort", "oldest"))).containsExactly(4L, 2L, 3L, 1L);

    // H2는 인덱스 순서로 읽어 id ASC가 없어도 맞을 수 있어 SQL도 본다 (PostSearchTest 8번과 같은 이유)
    String sql =
        sqlSession
            .getConfiguration()
            .getMappedStatement(PostMapper.class.getName() + ".findPage")
            .getBoundSql(
                Map.of("keywords", List.of(), "oldestFirst", true, "limit", 20, "offset", 0L))
            .getSql();
    assertThat(sql).containsIgnoringWhitespaces("ORDER BY p.created_at ASC, p.id ASC");
  }

  // 2
  @Test
  void sort가_oldest면_분류_검색어_2쪽과_함께_써도_오래된순이다() throws Exception {
    // Given 질문이면서 「지역」이 든 글은 1·3·5번 (번호가 클수록 새 글)
    insertPost(1, "QUESTION", "지역 하나", "2026-12-03 10:00:00");
    insertPost(2, "FREE", "지역 자유", "2026-12-03 11:00:00");
    insertPost(3, "QUESTION", "지역 둘", "2026-12-03 12:00:00");
    insertPost(4, "QUESTION", "다른 질문", "2026-12-03 13:00:00");
    insertPost(5, "QUESTION", "지역 셋", "2026-12-03 14:00:00");
    String[] first = {
      "sort", "oldest", "category", "QUESTION", "keyword", "지역", "size", "2", "page", "1"
    };
    String[] second = first.clone();
    second[9] = "2";

    // When · Then
    assertThat(postIds(list(first))).containsExactly(1L, 3L);
    JsonNode page2 = list(second);
    assertThat(postIds(page2)).containsExactly(5L);
    assertThat(page2.path("totalCount").asLong()).isEqualTo(3);
  }

  // 3 (회귀 보호)
  @Test
  void sort가_없거나_빈_값_latest_모르는_값이면_최신순이다() throws Exception {
    // Given
    insertPost(1, "FREE", "오래된 글", "2026-12-03 10:00:00");
    insertPost(2, "FREE", "같은 초", "2026-12-03 11:00:00");
    insertPost(3, "FREE", "같은 초", "2026-12-03 11:00:00");

    // When · Then
    assertThat(postIds(list())).containsExactly(3L, 2L, 1L);
    for (String sort : List.of("", "latest", "OLDEST", "popular")) {
      assertThat(postIds(list("sort", sort))).as("sort=%s", sort).containsExactly(3L, 2L, 1L);
    }
  }
}
