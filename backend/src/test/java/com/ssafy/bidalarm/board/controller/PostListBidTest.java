package com.ssafy.bidalarm.board.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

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

/** FR-BOARD-03.8 글 목록·관련 글 한 줄의 공고 요약 bid. 비로그인 호출. */
@SpringBootTest
@AutoConfigureMockMvc
class PostListBidTest {

  private static final String BID_A = "R26BK01736987";
  private static final String BID_B = "R26BK01766517";

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "owner@member.test", "홍길동", "ACTIVE");
    insertMember(4, "gone@member.test", "김탈퇴", "INACTIVE");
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
    jdbc.update("DELETE FROM bid_notice WHERE bid_no IN (?, ?)", BID_A, BID_B);
    jdbc.update("DELETE FROM bid WHERE bid_no IN (?, ?)", BID_A, BID_B);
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

  private void insertNotice(String bidNo, String ord, String status, String title) {
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, demand_agency_name,"
            + " estimated_price, budget_amount, close_at, raw_json, collected_at)"
            + " VALUES (?, ?, ?, ?, '서울시청', 1000000, 1200000,"
            + " '2026-12-20 10:00:00', '{}', '2026-12-01 09:00:00')",
        bidNo,
        ord,
        status,
        title);
  }

  private void insertPost(long id, long memberId, String category, String title, String bidNo) {
    jdbc.update(
        "INSERT INTO post (id, member_id, category, title, content, bid_no, created_at,"
            + " updated_at) VALUES (?, ?, ?, ?, '본문', ?, '2026-12-03 10:00:00',"
            + " '2026-12-03 10:00:00')",
        id,
        memberId,
        category,
        title,
        bidNo);
  }

  private JsonNode json(String uri) throws Exception {
    String body =
        mockMvc.perform(get(URI.create(uri))).andReturn().getResponse().getContentAsString();
    return objectMapper.readTree(body);
  }

  private JsonNode listItem(int index) throws Exception {
    return json("/api/posts").path("data").path("items").path(index);
  }

  private List<String> keys(JsonNode node) {
    List<String> keys = new ArrayList<>();
    node.fieldNames().forEachRemaining(keys::add);
    return keys;
  }

  // 1
  @Test
  void 공고를_붙인_글의_한_줄에_bid_세_키가_있고_값이_공고_요약이다() throws Exception {
    // Given
    insertBid(BID_A);
    insertNotice(BID_A, "000", "ACTIVE", "A 공고 제목");
    insertPost(1, 1, "FREE", "제목", BID_A);

    // When
    JsonNode bid = listItem(0).path("bid");

    // Then
    assertThat(keys(bid)).containsExactlyInAnyOrder("bidNoticeNo", "title", "status");
    assertThat(bid.path("bidNoticeNo").asText()).isEqualTo(BID_A);
    assertThat(bid.path("title").asText()).isEqualTo("A 공고 제목");
    assertThat(bid.path("status").asText()).isEqualTo("ACTIVE");
  }

  // 2
  @Test
  void 공고가_없는_글은_bid_키가_있고_값이_null이다() throws Exception {
    // Given
    insertPost(1, 1, "FREE", "제목", null);

    // When
    JsonNode item = listItem(0);

    // Then
    assertThat(keys(item)).contains("bid");
    assertThat(item.path("bid").isNull()).isTrue();
  }

  // 3
  @Test
  void 차수가_둘이면_bid_title은_최신_차수_제목이다() throws Exception {
    // Given
    insertBid(BID_A);
    insertNotice(BID_A, "000", "ACTIVE", "0차 제목");
    insertNotice(BID_A, "001", "ACTIVE", "1차 제목");
    insertPost(1, 1, "FREE", "제목", BID_A);

    // When
    JsonNode bid = listItem(0).path("bid");

    // Then
    assertThat(bid.path("title").asText()).isEqualTo("1차 제목");
  }

  // 4
  @Test
  void 최신_차수가_취소면_bid_status는_CANCELED다() throws Exception {
    // Given
    insertBid(BID_A);
    insertNotice(BID_A, "000", "ACTIVE", "0차 제목");
    insertNotice(BID_A, "001", "CANCELED", "1차 제목");
    insertPost(1, 1, "FREE", "제목", BID_A);

    // When
    JsonNode bid = listItem(0).path("bid");

    // Then
    assertThat(bid.path("status").asText()).isEqualTo("CANCELED");
  }

  // 5
  @Test
  void bid_행만_있고_bid_notice가_없으면_bid는_null이다() throws Exception {
    // Given
    insertBid(BID_A);
    insertPost(1, 1, "FREE", "제목", BID_A);

    // When
    JsonNode item = listItem(0);

    // Then
    assertThat(keys(item)).contains("bid");
    assertThat(item.path("bid").isNull()).isTrue();
  }

  // 6
  @Test
  void 두_차수_공고를_붙인_글_하나는_목록에_한_줄_totalCount_1이다() throws Exception {
    // Given
    insertBid(BID_A);
    insertNotice(BID_A, "000", "ACTIVE", "0차 제목");
    insertNotice(BID_A, "001", "ACTIVE", "1차 제목");
    insertPost(1, 1, "FREE", "제목", BID_A);

    // When
    JsonNode data = json("/api/posts").path("data");

    // Then
    assertThat(data.path("items").size()).isEqualTo(1);
    assertThat(data.path("totalCount").asInt()).isEqualTo(1);
  }

  // 7
  @Test
  void 목록의_bid와_글_보기의_bid_세_값이_같다() throws Exception {
    // Given
    insertBid(BID_A);
    insertNotice(BID_A, "000", "ACTIVE", "A 공고 제목");
    insertPost(1, 1, "FREE", "제목", BID_A);

    // When
    JsonNode listBid = listItem(0).path("bid");
    JsonNode detailBid = json("/api/posts/1").path("data").path("bid");

    // Then
    assertThat(listBid.isObject()).isTrue();
    for (String key : List.of("bidNoticeNo", "title", "status")) {
      assertThat(listBid.path(key).asText()).isEqualTo(detailBid.path(key).asText());
    }
  }

  // 8
  @Test
  void 글쓴이가_탈퇴해도_bid는_그대로이고_author_withdrawn은_true다() throws Exception {
    // Given
    insertBid(BID_A);
    insertNotice(BID_A, "000", "ACTIVE", "A 공고 제목");
    insertPost(1, 4, "FREE", "제목", BID_A);

    // When
    JsonNode item = listItem(0);

    // Then
    assertThat(item.path("author").path("withdrawn").asBoolean()).isTrue();
    assertThat(item.path("bid").path("bidNoticeNo").asText()).isEqualTo(BID_A);
  }

  // 9
  @Test
  void 분류와_검색어로_거른_뒤_남은_줄에도_bid가_있다() throws Exception {
    // Given
    insertBid(BID_A);
    insertNotice(BID_A, "000", "ACTIVE", "A 공고 제목");
    insertPost(1, 1, "QUESTION", "지역 제한 질문", BID_A);
    insertPost(2, 1, "FREE", "잡담", null);

    // When
    JsonNode data = json("/api/posts?category=QUESTION&keyword=%EC%A7%80%EC%97%AD").path("data");

    // Then
    assertThat(data.path("items").size()).isEqualTo(1);
    assertThat(data.path("items").path(0).path("bid").path("bidNoticeNo").asText())
        .isEqualTo(BID_A);
  }

  // 10
  @Test
  void 관련_글_1쪽과_2쪽_모두_bid가_정리된_공고번호다() throws Exception {
    // Given
    insertBid(BID_A);
    insertNotice(BID_A, "000", "ACTIVE", "A 공고 제목");
    insertPost(1, 1, "FREE", "제목", BID_A);
    insertPost(2, 1, "FREE", "제목", BID_A);
    String path = "/api/bids/%20" + BID_A.toLowerCase() + "%20/posts?size=1";

    // When
    JsonNode page1 = json(path + "&page=1").path("data").path("items");
    JsonNode page2 = json(path + "&page=2").path("data").path("items");

    // Then
    assertThat(page1.size()).isEqualTo(1);
    assertThat(page2.size()).isEqualTo(1);
    assertThat(page1.path(0).path("bid").path("bidNoticeNo").asText()).isEqualTo(BID_A);
    assertThat(page2.path(0).path("bid").path("bidNoticeNo").asText()).isEqualTo(BID_A);
  }
}
