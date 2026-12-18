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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
 * FR-MYPAGE-02.1 내 글 목록 GET /api/members/me/posts. H2 + 고정 시계(KST 2026-12-18 10:00). 케이스 번호는 승인된
 * 표(1~6).
 */
@SpringBootTest
@AutoConfigureMockMvc
class MyPostsTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final long ME = 1; // 로그인한 회원 (회사 10)
  private static final long COLLEAGUE = 2; // 같은 회사 동료
  private static final long STRANGER = 3; // 다른 회사 회원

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
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM comment");
    jdbc.update("DELETE FROM post");
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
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

  private void insertMyPosts(int count) {
    for (int i = 1; i <= count; i++) {
      insertPost(i, ME, "FREE", "글" + i, "2026-12-17 10:%02d:00".formatted(i));
    }
  }

  private String access(long memberId, long companyId) {
    return accessTokenProvider.issue(memberId, companyId, "OWNER").token();
  }

  private ResultActions mine(String accessToken, String... params) throws Exception {
    MockHttpServletRequestBuilder request = get("/api/members/me/posts");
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

  private List<Long> postIds(JsonNode data) {
    List<Long> ids = new ArrayList<>();
    data.path("items").forEach(item -> ids.add(item.path("postId").asLong()));
    return ids;
  }

  // 1
  @Test
  void 내_글만_최신순으로_나오고_같은_초면_번호가_큰_글이_먼저이며_totalCount는_3이다() throws Exception {
    // Given 내 글 3개(분류 다름, 1·2번은 같은 초), 동료 글, 다른 회사 글
    insertPost(1, ME, "QUESTION", "질문 글", "2026-12-17 10:00:00");
    insertPost(2, ME, "INFO", "정보 글", "2026-12-17 10:00:00");
    insertPost(3, ME, "BID_REVIEW", "후기 글", "2026-12-16 10:00:00");
    insertPost(4, COLLEAGUE, "FREE", "동료 글", "2026-12-18 09:00:00");
    insertPost(5, STRANGER, "FREE", "다른 회사 글", "2026-12-18 09:30:00");

    // When
    ResultActions result = mine(access(ME, 10));

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
    assertThat(postIds(data(result))).containsExactly(2L, 1L, 3L);
    assertThat(data(result).path("totalCount").asLong()).isEqualTo(3);
  }

  // 2
  @Test
  void 공고를_붙이고_댓글이_달린_내_글은_글_목록의_한_줄과_JSON이_똑같다() throws Exception {
    // Given 공고를 붙인 글에 댓글 2개
    jdbc.update(
        "INSERT INTO bid (bid_no, created_at) VALUES ('R26BK00000001', '2026-12-01 09:00:00')");
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, raw_json, collected_at)"
            + " VALUES ('R26BK00000001', '000', 'ACTIVE', '도로 보수 공사', '{}', '2026-12-01 09:00:00')");
    jdbc.update(
        "INSERT INTO post (id, member_id, category, title, content, bid_no, created_at, updated_at)"
            + " VALUES (7, 1, 'QUESTION', '공고 질문', '본문', 'R26BK00000001',"
            + " '2026-12-17 10:00:00', '2026-12-17 10:00:00')");
    for (int i = 1; i <= 2; i++) {
      jdbc.update(
          "INSERT INTO comment (id, post_id, parent_id, member_id, content, deleted_at,"
              + " created_at, updated_at) VALUES (?, 7, NULL, 2, '댓글', NULL,"
              + " '2026-12-17 11:00:00', '2026-12-17 11:00:00')",
          i);
    }

    // When
    JsonNode mineItem = data(mine(access(ME, 10))).path("items").get(0);
    JsonNode boardItem = data(mockMvc.perform(get("/api/posts"))).path("items").get(0);

    // Then
    assertThat(mineItem.path("bid").path("bidNoticeNo").asText()).isEqualTo("R26BK00000001");
    assertThat(mineItem.path("commentCount").asInt()).isEqualTo(2);
    assertThat(mineItem).isEqualTo(boardItem);
  }

  // 3
  @Test
  void 내_글_3개를_size_2로_나누면_2개_1개_빈_목록이고_totalCount는_모두_3이다() throws Exception {
    // Given
    insertMyPosts(3);

    // When
    JsonNode page1 = data(mine(access(ME, 10), "size", "2", "page", "1"));
    JsonNode page2 = data(mine(access(ME, 10), "size", "2", "page", "2"));
    JsonNode page3 = data(mine(access(ME, 10), "size", "2", "page", "3"));

    // Then
    assertThat(postIds(page1)).containsExactly(3L, 2L);
    assertThat(postIds(page2)).containsExactly(1L);
    assertThat(page3.path("items")).isEmpty();
    for (JsonNode page : List.of(page1, page2, page3)) {
      assertThat(page.path("totalCount").asLong()).isEqualTo(3);
    }
  }

  // 4
  @Test
  void 쓴_글이_없으면_200_빈_items_totalCount_0_page_1_size_20이다() throws Exception {
    // Given 남의 글만 있음
    insertPost(1, COLLEAGUE, "FREE", "동료 글", "2026-12-17 10:00:00");
    insertPost(2, STRANGER, "FREE", "다른 회사 글", "2026-12-17 10:00:00");

    // When
    ResultActions result = mine(access(ME, 10));

    // Then
    result.andExpect(status().isOk());
    JsonNode data = data(result);
    assertThat(data.path("items").isArray()).isTrue();
    assertThat(data.path("items")).isEmpty();
    assertThat(data.path("totalCount").asLong()).isZero();
    assertThat(data.path("page").asInt()).isEqualTo(1);
    assertThat(data.path("size").asInt()).isEqualTo(20);
  }

  // 5
  @ParameterizedTest
  @CsvSource({"page,0", "size,101"})
  void page나_size가_범위를_벗어나면_400_INVALID_INPUT이다(String name, String value) throws Exception {
    // When / Then
    mine(access(ME, 10), name, value)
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
  void 탈퇴한_회원의_남은_Access는_page_0이어도_401_UNAUTHORIZED이다() throws Exception {
    // Given 발급 뒤 탈퇴
    String remaining = access(ME, 10);
    jdbc.update("UPDATE member SET status = 'INACTIVE' WHERE id = 1");

    // When / Then 401이 400보다 먼저
    mine(remaining, "page", "0")
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }
}
