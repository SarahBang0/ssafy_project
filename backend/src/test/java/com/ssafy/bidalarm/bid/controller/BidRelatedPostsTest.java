package com.ssafy.bidalarm.bid.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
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
import org.springframework.test.web.servlet.ResultActions;

/** FR-BID-04.1 공고별 관련 글 GET /api/bids/{bidNo}/posts. 비로그인 호출. */
@SpringBootTest
@AutoConfigureMockMvc
class BidRelatedPostsTest {

  private static final String BID_A = "R26BK01736987";
  private static final String BID_B = "R26BK01766517";
  private static final String BID_C = "R26BK01774551";
  private static final String MISSING = "R26BK09999999";

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "owner@member.test", "홍길동", "ACTIVE");
    insertMember(4, "gone@member.test", "김탈퇴", "INACTIVE");
    insertBid(BID_A);
    insertNotice(BID_A, "000", "ACTIVE");
    insertBid(BID_B);
    insertNotice(BID_B, "000", "ACTIVE");
    insertBid(BID_C);
    insertNotice(BID_C, "000", "ACTIVE");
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
    String in = "IN (?, ?, ?)";
    jdbc.update("DELETE FROM bid_notice WHERE bid_no " + in, BID_A, BID_B, BID_C);
    jdbc.update("DELETE FROM bid WHERE bid_no " + in, BID_A, BID_B, BID_C);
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

  private void insertBid(String bidNo) {
    jdbc.update("INSERT INTO bid (bid_no, created_at) VALUES (?, '2026-12-01 09:00:00')", bidNo);
  }

  private void insertNotice(String bidNo, String ord, String status) {
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, demand_agency_name,"
            + " estimated_price, budget_amount, close_at, raw_json, collected_at)"
            + " VALUES (?, ?, ?, '공고 제목', '서울시청', 1000000, 1200000,"
            + " '2026-12-20 10:00:00', '{}', '2026-12-01 09:00:00')",
        bidNo,
        ord,
        status);
  }

  private void insertPost(long id, long memberId, String bidNo) {
    jdbc.update(
        "INSERT INTO post (id, member_id, category, title, content, bid_no, created_at,"
            + " updated_at) VALUES (?, ?, 'FREE', '제목', '본문', ?, '2026-12-03 10:00:00',"
            + " '2026-12-03 10:00:00')",
        id,
        memberId,
        bidNo);
  }

  private ResultActions related(String pathBidNo, String... params) throws Exception {
    // %20 같은 인코딩을 그대로 보내려고 URI로 만든다 (BidDetailControllerTest와 같음)
    var request = get(URI.create("/api/bids/" + pathBidNo + "/posts"));
    for (int i = 0; i < params.length; i += 2) {
      request.param(params[i], params[i + 1]);
    }
    return mockMvc.perform(request);
  }

  private JsonNode root(ResultActions r) throws Exception {
    return objectMapper.readTree(r.andReturn().getResponse().getContentAsString());
  }

  private List<String> keys(JsonNode node) {
    List<String> keys = new ArrayList<>();
    node.fieldNames().forEachRemaining(keys::add);
    return keys;
  }

  private List<Long> postIds(JsonNode items) {
    List<Long> ids = new ArrayList<>();
    items.forEach(item -> ids.add(item.path("postId").asLong()));
    return ids;
  }

  // 1
  @Test
  void 공고에_붙은_글만_id_큰_순으로_나오고_한_줄_키가_글_목록과_같다() throws Exception {
    // Given
    insertPost(1, 1, BID_A);
    insertPost(2, 1, BID_A);
    insertPost(3, 1, BID_B);
    insertPost(4, 1, null);

    // When
    ResultActions result = related(BID_A);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.error").isEmpty())
        .andExpect(jsonPath("$.data.totalCount").value(2))
        .andExpect(jsonPath("$.data.page").value(1))
        .andExpect(jsonPath("$.data.size").value(20));
    JsonNode data = root(result).path("data");
    assertThat(postIds(data.path("items"))).containsExactly(2L, 1L);
    JsonNode listItem = root(mockMvc.perform(get("/api/posts"))).path("data").path("items").path(0);
    assertThat(keys(data.path("items").path(0)))
        .containsExactlyInAnyOrderElementsOf(keys(listItem));
    assertThat(keys(data.path("items").path(0)))
        .containsExactlyInAnyOrder(
            "postId", "category", "title", "author", "createdAt", "commentCount", "bid");
  }

  // 2
  @Test
  void 공고에_차수가_둘이고_최신이_취소여도_글이_나온다() throws Exception {
    // Given
    insertNotice(BID_A, "001", "CANCELED");
    insertPost(1, 1, BID_A);

    // When
    ResultActions result = related(BID_A);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.totalCount").value(1));
    assertThat(postIds(root(result).path("data").path("items"))).containsExactly(1L);
  }

  // 3
  @Test
  void 붙은_글이_없는_공고는_빈_목록과_totalCount_0이다() throws Exception {
    // Given 공고 C에는 글이 없다
    insertPost(1, 1, BID_A);

    // When / Then
    related(BID_C)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items.length()").value(0))
        .andExpect(jsonPath("$.data.totalCount").value(0));
  }

  // 4
  @Test
  void 없는_공고번호는_404_BID_NOT_FOUND다() throws Exception {
    related(MISSING)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("BID_NOT_FOUND"));
  }

  // 5
  @Test
  void 공고번호가_21자면_400_INVALID_INPUT이다() throws Exception {
    related("R26BK0173698712345678")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 6
  @Test
  void 공고번호가_소문자_앞뒤_공백이어도_그_공고_글이_나온다() throws Exception {
    // Given
    insertPost(1, 1, BID_A);
    insertPost(2, 1, BID_A);

    // When
    ResultActions result = related("%20" + BID_A.toLowerCase() + "%20");

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.totalCount").value(2));
    assertThat(postIds(root(result).path("data").path("items"))).containsExactly(2L, 1L);
  }

  // 7
  @Test
  void size가_101이면_400_INVALID_INPUT이다() throws Exception {
    related(BID_A, "size", "101")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 8
  @Test
  void 글보다_큰_쪽은_빈_목록이고_totalCount는_그대로다() throws Exception {
    // Given
    insertPost(1, 1, BID_A);
    insertPost(2, 1, BID_A);

    // When / Then
    related(BID_A, "page", "2", "size", "2")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items.length()").value(0))
        .andExpect(jsonPath("$.data.totalCount").value(2));
  }

  // 9
  @Test
  void 탈퇴한_회원의_글도_나오고_author는_withdrawn이다() throws Exception {
    // Given
    insertPost(1, 4, BID_A);

    // When
    ResultActions result = related(BID_A);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items[0].author.companyId").value((Object) null))
        .andExpect(jsonPath("$.data.items[0].author.companyName").value((Object) null))
        .andExpect(jsonPath("$.data.items[0].author.withdrawn").value(true));
    JsonNode author = root(result).path("data").path("items").path(0).path("author");
    assertThat(keys(author)).containsExactlyInAnyOrder("companyId", "companyName", "withdrawn");
  }

  // 10
  @Test
  void 없는_공고번호와_page_0이_같이_오면_입력_검사가_먼저라_400이다() throws Exception {
    related(MISSING, "page", "0")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }
}
