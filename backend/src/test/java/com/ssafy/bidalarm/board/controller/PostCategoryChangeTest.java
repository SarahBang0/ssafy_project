package com.ssafy.bidalarm.board.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** FR-BOARD-01.12 분류 바꾸기(INFO·BID_REVIEW 추가, BID_TALK 제거). H2 + 고정 시계(KST 2026-12-08 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class PostCategoryChangeTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final long MINE = 100;
  private static final long OTHERS = 200;

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-08T01:00:00Z"), KST);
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
    insertMember(2, 10, "member@member.test", "박둘째");
    insertMember(3, 20, "third@member.test", "최셋째");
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

  private void insertMember(long id, long companyId, String email, String name) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, 'x', ?, 'OWNER', 'ACTIVE')",
        id,
        companyId,
        email,
        name);
  }

  private void insertPost(long id, long memberId, String category, String title) {
    jdbc.update(
        "INSERT INTO post (id, member_id, category, title, content, created_at, updated_at)"
            + " VALUES (?, ?, ?, ?, '본문', '2026-12-07 10:00:00', '2026-12-07 10:00:00')",
        id,
        memberId,
        category,
        title);
  }

  private String token(long memberId, long companyId) {
    return accessTokenProvider.issue(memberId, companyId, "OWNER").token();
  }

  private Map<String, Object> body(String category) {
    Map<String, Object> map = new LinkedHashMap<>();
    map.put("category", category);
    map.put("title", "제목");
    map.put("content", "본문");
    return map;
  }

  private ResultActions create(String category, String token) throws Exception {
    return mockMvc.perform(
        post("/api/posts")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body(category)))
            .header("Authorization", "Bearer " + token));
  }

  private ResultActions edit(long postId, String category, String token) throws Exception {
    return mockMvc.perform(
        put("/api/posts/" + postId)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body(category)))
            .header("Authorization", "Bearer " + token));
  }

  private ResultActions view(long postId, String token) throws Exception {
    return mockMvc.perform(get("/api/posts/" + postId).header("Authorization", "Bearer " + token));
  }

  private ResultActions list(String category) throws Exception {
    MockHttpServletRequestBuilder request = get("/api/posts");
    if (category != null) {
      request.param("category", category);
    }
    return mockMvc.perform(request);
  }

  private JsonNode data(ResultActions r) throws Exception {
    return objectMapper.readTree(r.andReturn().getResponse().getContentAsString()).path("data");
  }

  private int postCount() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM post", Integer.class);
  }

  private String dbCategory(long postId) {
    return jdbc.queryForObject("SELECT category FROM post WHERE id = ?", String.class, postId);
  }

  // 1
  @ParameterizedTest
  @ValueSource(strings = {"INFO", "BID_REVIEW"})
  void 새_분류로_글을_쓰면_201이고_같은_번호로_보면_그_분류다(String category) throws Exception {
    // Given 로그인 회원
    String token = token(2, 10);

    // When
    ResultActions result = create(category, token).andExpect(status().isCreated());

    // Then
    long postId = data(result).path("postId").asLong();
    view(postId, token)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.category").value(category));
  }

  // 2
  @Test
  void 내_FREE_글을_BID_REVIEW로_고치면_200이고_다시_봐도_BID_REVIEW다() throws Exception {
    // Given
    insertPost(MINE, 2, "FREE", "내 글");
    String token = token(2, 10);

    // When
    ResultActions result = edit(MINE, "BID_REVIEW", token);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.category").value("BID_REVIEW"));
    view(MINE, token).andExpect(jsonPath("$.data.category").value("BID_REVIEW"));
  }

  // 3
  @Test
  void 없어진_BID_TALK으로_글을_쓰면_400이고_글이_늘지_않는다() throws Exception {
    // Given
    int before = postCount();

    // When
    ResultActions result = create("BID_TALK", token(2, 10));

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertThat(postCount()).isEqualTo(before);
  }

  // 4
  @Test
  void 내_글을_BID_TALK으로_고치면_400이고_분류는_그대로다() throws Exception {
    // Given
    insertPost(MINE, 2, "FREE", "내 글");
    String token = token(2, 10);

    // When
    ResultActions result = edit(MINE, "BID_TALK", token);

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    view(MINE, token).andExpect(jsonPath("$.data.category").value("FREE"));
  }

  // 5
  @Test
  void 남의_글을_BID_TALK으로_고치면_입력_검사보다_먼저_403이다() throws Exception {
    // Given 글쓴이는 회원 2, 고치는 사람은 회원 3
    insertPost(OTHERS, 2, "FREE", "남의 글");

    // When
    ResultActions result = edit(OTHERS, "BID_TALK", token(3, 20));

    // Then
    result.andExpect(status().isForbidden());
    assertThat(dbCategory(OTHERS)).isEqualTo("FREE");
  }

  // 6
  @Test
  void 목록을_BID_TALK으로_걸러_보면_400이다() throws Exception {
    // Given 없음

    // When / Then
    list("BID_TALK")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 7
  @Test
  void 목록을_INFO로_걸러_보면_INFO_글_2개만_나오고_totalCount가_2다() throws Exception {
    // Given INFO 2, BID_REVIEW 1, FREE 1
    insertPost(1, 2, "INFO", "정보 하나");
    insertPost(2, 2, "BID_REVIEW", "후기");
    insertPost(3, 2, "INFO", "정보 둘");
    insertPost(4, 2, "FREE", "자유");

    // When
    ResultActions result = list("INFO").andExpect(status().isOk());

    // Then
    result.andExpect(jsonPath("$.data.totalCount").value(2));
    List<String> categories = new ArrayList<>();
    data(result).path("items").forEach(i -> categories.add(i.path("category").asText()));
    assertThat(categories).containsExactly("INFO", "INFO");
  }

  // 8
  @Test
  void 목록_category가_소문자_info면_400이다() throws Exception {
    // Given 없음

    // When / Then
    list("info")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 9
  @Test
  void DB에_BID_TALK을_직접_넣으면_CHECK_위반으로_막힌다() {
    // Given 회원 2

    // When / Then
    assertThatThrownBy(() -> insertPost(999, 2, "BID_TALK", "옛 분류"))
        .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
  }
}
