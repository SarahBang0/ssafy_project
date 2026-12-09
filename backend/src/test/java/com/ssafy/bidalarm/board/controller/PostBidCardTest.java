package com.ssafy.bidalarm.board.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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

/** FR-BOARD-03.2 글 응답의 공고 카드 data.bid. H2 + 고정 시계(KST 2026-12-04 12:00:00.700). */
@SpringBootTest
@AutoConfigureMockMvc
class PostBidCardTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String BID_A = "R26BK01736987";
  private static final String BID_B = "R26BK01766517";
  private static final String BID_C = "R26BK01774551";
  private static final String BID_D = "R26BK01780001";
  private static final String BID_E = "R26BK01780002";
  private static final long POST_ID = 7;
  private static final List<String> CARD_KEYS =
      List.of(
          "bidNoticeNo",
          "title",
          "demandAgencyName",
          "estimatedPrice",
          "budgetAmount",
          "closeAt",
          "status");

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-04T03:00:00.700Z"), KST);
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
    String in = "IN (?, ?, ?, ?, ?)";
    jdbc.update("DELETE FROM bid_notice WHERE bid_no " + in, BID_A, BID_B, BID_C, BID_D, BID_E);
    jdbc.update("DELETE FROM bid WHERE bid_no " + in, BID_A, BID_B, BID_C, BID_D, BID_E);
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

  private void insertNotice(
      String bidNo,
      String ord,
      String status,
      String title,
      String agency,
      Long estimated,
      Long budget,
      String closeAt) {
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, demand_agency_name,"
            + " estimated_price, budget_amount, close_at, raw_json, collected_at)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, '{}', '2026-12-01 09:00:00')",
        bidNo,
        ord,
        status,
        title,
        agency,
        estimated,
        budget,
        closeAt);
  }

  /** 공고 카드 1번의 기본 공고: '000' ACTIVE. */
  private void insertCardBid(String bidNo) {
    insertBid(bidNo);
    insertNotice(
        bidNo, "000", "ACTIVE", "카드 공고 제목", "서울시청", 1_000_000L, 1_200_000L, "2026-12-20 10:00:00");
  }

  private void insertPost(long id, long memberId, String bidNo) {
    jdbc.update(
        "INSERT INTO post (id, member_id, category, title, content, bid_no, created_at,"
            + " updated_at) VALUES (?, ?, 'FREE', '제목', '본문', ?, '2026-12-03 10:00:00',"
            + " '2026-12-03 11:30:15')",
        id,
        memberId,
        bidNo);
  }

  private String token() {
    return accessTokenProvider.issue(1, 10, "OWNER").token();
  }

  private ResultActions view(long postId, String accessToken) throws Exception {
    var request = get("/api/posts/" + postId);
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  private JsonNode data(ResultActions r) throws Exception {
    return objectMapper.readTree(r.andReturn().getResponse().getContentAsString()).path("data");
  }

  private List<String> keys(JsonNode node) {
    List<String> keys = new ArrayList<>();
    node.fieldNames().forEachRemaining(keys::add);
    return keys;
  }

  private Map<String, Object> body(String bidNo) {
    Map<String, Object> map = new LinkedHashMap<>();
    map.put("category", "FREE");
    map.put("title", "제목");
    map.put("content", "본문");
    if (bidNo != null) {
      map.put("bidNo", bidNo);
    }
    return map;
  }

  private void expectCard(JsonNode bid, String bidNo) {
    assertThat(keys(bid)).containsExactlyInAnyOrderElementsOf(CARD_KEYS);
    assertThat(bid.path("bidNoticeNo").asText()).isEqualTo(bidNo);
    assertThat(bid.path("title").asText()).isEqualTo("카드 공고 제목");
    assertThat(bid.path("demandAgencyName").asText()).isEqualTo("서울시청");
    assertThat(bid.path("estimatedPrice").isNumber()).isTrue();
    assertThat(bid.path("estimatedPrice").asLong()).isEqualTo(1_000_000L);
    assertThat(bid.path("budgetAmount").isNumber()).isTrue();
    assertThat(bid.path("budgetAmount").asLong()).isEqualTo(1_200_000L);
    assertThat(bid.path("closeAt").asText()).isEqualTo("2026-12-20T10:00:00+09:00");
    assertThat(bid.path("status").asText()).isEqualTo("ACTIVE");
  }

  // 1
  @Test
  void 공고가_붙은_글을_보면_bid가_키_7개의_카드이고_값이_DB와_같다() throws Exception {
    // Given
    insertCardBid(BID_A);
    insertPost(POST_ID, 1, BID_A);

    // When
    JsonNode bid = data(view(POST_ID, token()).andExpect(status().isOk())).path("bid");

    // Then
    expectCard(bid, BID_A);
  }

  // 2
  @Test
  void 공고가_없는_글을_보면_bid_키는_있고_값은_null이다() throws Exception {
    // Given
    insertPost(POST_ID, 1, null);

    // When
    JsonNode data = data(view(POST_ID, token()).andExpect(status().isOk()));

    // Then
    assertThat(data.has("bid")).isTrue();
    assertThat(data.path("bid").isNull()).isTrue();
  }

  // 3
  @Test
  void 같은_공고의_차수가_둘이면_카드는_최신_차수_001의_제목과_마감이다() throws Exception {
    // Given
    insertBid(BID_B);
    insertNotice(BID_B, "000", "ACTIVE", "옛 제목", "서울시청", 1L, 2L, "2026-12-20 10:00:00");
    insertNotice(BID_B, "001", "ACTIVE", "정정된 제목", "서울시청", 1L, 2L, "2026-12-25 15:30:00");
    insertPost(POST_ID, 1, BID_B);

    // When
    JsonNode bid = data(view(POST_ID, token()).andExpect(status().isOk())).path("bid");

    // Then
    assertThat(bid.path("title").asText()).isEqualTo("정정된 제목");
    assertThat(bid.path("closeAt").asText()).isEqualTo("2026-12-25T15:30:00+09:00");
  }

  // 4
  @Test
  void 최신_차수가_취소공고면_카드_status는_CANCELED이고_제목은_그_차수_것이다() throws Exception {
    // Given
    insertBid(BID_C);
    insertNotice(BID_C, "000", "ACTIVE", "처음 제목", "서울시청", 1L, 2L, "2026-12-20 10:00:00");
    insertNotice(BID_C, "002", "CANCELED", "취소 제목", "서울시청", 1L, 2L, "2026-12-20 10:00:00");
    insertPost(POST_ID, 1, BID_C);

    // When
    JsonNode bid = data(view(POST_ID, token()).andExpect(status().isOk())).path("bid");

    // Then
    assertThat(bid.path("status").asText()).isEqualTo("CANCELED");
    assertThat(bid.path("title").asText()).isEqualTo("취소 제목");
  }

  // 5
  @Test
  void 공고번호를_붙여_글을_쓰면_201_응답의_bid가_그_공고_카드다() throws Exception {
    // Given
    insertCardBid(BID_A);

    // When
    ResultActions result =
        mockMvc.perform(
            post("/api/posts")
                .header("Authorization", "Bearer " + token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body(BID_A))));

    // Then
    JsonNode bid = data(result.andExpect(status().isCreated())).path("bid");
    expectCard(bid, BID_A);
  }

  // 6
  @Test
  void 공고_없는_글을_bidNo_없이_고치면_200_응답에_bid_null_키가_있다() throws Exception {
    // Given
    insertPost(POST_ID, 1, null);

    // When
    ResultActions result =
        mockMvc.perform(
            put("/api/posts/" + POST_ID)
                .header("Authorization", "Bearer " + token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body(null))));

    // Then
    JsonNode data = data(result.andExpect(status().isOk()));
    assertThat(data.has("bid")).isTrue();
    assertThat(data.path("bid").isNull()).isTrue();
  }

  // 7
  @Test
  void 비로그인과_탈퇴한_글쓴이의_글도_200이고_카드는_1번과_같다() throws Exception {
    // Given 비로그인으로 보는 글, 글쓴이가 INACTIVE인 글
    insertCardBid(BID_A);
    insertPost(POST_ID, 1, BID_A);
    insertPost(POST_ID + 1, 4, BID_A);

    // When / Then
    JsonNode anonymous = data(view(POST_ID, null).andExpect(status().isOk()));
    expectCard(anonymous.path("bid"), BID_A);
    JsonNode withdrawn = data(view(POST_ID + 1, token()).andExpect(status().isOk()));
    expectCard(withdrawn.path("bid"), BID_A);
  }

  // 8
  @Test
  void 최신_차수의_기관_금액_마감이_NULL이면_네_칸이_null이고_키는_있다() throws Exception {
    // Given
    insertBid(BID_D);
    insertNotice(BID_D, "000", "ACTIVE", "빈 칸 공고", null, null, null, null);
    insertPost(POST_ID, 1, BID_D);

    // When
    JsonNode bid = data(view(POST_ID, token()).andExpect(status().isOk())).path("bid");

    // Then
    assertThat(keys(bid)).containsExactlyInAnyOrderElementsOf(CARD_KEYS);
    for (String key : List.of("demandAgencyName", "estimatedPrice", "budgetAmount", "closeAt")) {
      assertThat(bid.has(key)).isTrue();
      assertThat(bid.path(key).isNull()).as(key).isTrue();
    }
  }

  // 9
  @Test
  void bid_행만_있고_bid_notice가_없으면_bid는_null이다() throws Exception {
    // Given
    insertBid(BID_E);
    insertPost(POST_ID, 1, BID_E);

    // When
    JsonNode data = data(view(POST_ID, token()).andExpect(status().isOk()));

    // Then
    assertThat(data.has("bid")).isTrue();
    assertThat(data.path("bid").isNull()).isTrue();
  }
}
