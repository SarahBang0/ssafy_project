package com.ssafy.bidalarm.board.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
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

/**
 * FR-BOARD-03.3 고치기에서 공고 바꾸기·빼기 PUT /api/posts/{postId} (bidNo). H2 + 고정 시계(KST 2026-12-09
 * 11:00:00).
 */
@SpringBootTest
@AutoConfigureMockMvc
class PostBidTagUpdateTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String BID_A = "R26BK01736987";
  private static final String BID_B = "R26BK01766517";
  private static final String MISSING = "R26BK99999999";
  private static final long POST_ID = 7;
  private static final LocalDateTime SEEDED = LocalDateTime.of(2026, 12, 9, 10, 0, 0);

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-09T02:00:00Z"), KST);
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
    insertMember(1, "owner@member.test", "홍길동");
    insertMember(2, "other@member.test", "이영희");
    insertBid(BID_A, "공고 A 제목");
    insertBid(BID_B, "공고 B 제목");
    insertPost(POST_ID, 1, BID_A);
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

  private void insertMember(long id, String email, String name) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, 10, ?, 'x', ?, 'OWNER', 'ACTIVE')",
        id,
        email,
        name);
  }

  private void insertBid(String bidNo, String title) {
    jdbc.update("INSERT INTO bid (bid_no, created_at) VALUES (?, '2026-12-01 09:00:00')", bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, demand_agency_name,"
            + " estimated_price, budget_amount, close_at, raw_json, collected_at)"
            + " VALUES (?, '000', 'ACTIVE', ?, '서울시청', 1000000, 1200000,"
            + " '2026-12-20 10:00:00', '{}', '2026-12-01 09:00:00')",
        bidNo,
        title);
  }

  private void insertPost(long id, long memberId, String bidNo) {
    jdbc.update(
        "INSERT INTO post (id, member_id, category, title, content, bid_no, created_at,"
            + " updated_at) VALUES (?, ?, 'FREE', '원래 제목', '원래 본문', ?, '2026-12-09 10:00:00',"
            + " '2026-12-09 10:00:00')",
        id,
        memberId,
        bidNo);
  }

  private String token(long memberId) {
    return accessTokenProvider.issue(memberId, 10, "OWNER").token();
  }

  private Map<String, Object> body(String title, boolean withBidNo, Object bidNo) {
    Map<String, Object> map = new LinkedHashMap<>();
    map.put("category", "INFO");
    map.put("title", title);
    map.put("content", "새 본문");
    if (withBidNo) {
      map.put("bidNo", bidNo);
    }
    return map;
  }

  private ResultActions edit(Map<String, Object> body, long memberId) throws Exception {
    return mockMvc.perform(
        put("/api/posts/" + POST_ID)
            .header("Authorization", "Bearer " + token(memberId))
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body)));
  }

  private JsonNode data(ResultActions r) throws Exception {
    return objectMapper.readTree(r.andReturn().getResponse().getContentAsString()).path("data");
  }

  private JsonNode reread() throws Exception {
    return data(
        mockMvc
            .perform(get("/api/posts/" + POST_ID).header("Authorization", "Bearer " + token(1)))
            .andExpect(status().isOk()));
  }

  private String dbBidNo() {
    return jdbc.queryForObject("SELECT bid_no FROM post WHERE id = ?", String.class, POST_ID);
  }

  private void expectUntouched() {
    Map<String, Object> row = jdbc.queryForMap("SELECT * FROM post WHERE id = " + POST_ID);
    assertThat(row.get("CATEGORY")).isEqualTo("FREE");
    assertThat(row.get("TITLE")).isEqualTo("원래 제목");
    assertThat(row.get("CONTENT")).isEqualTo("원래 본문");
    assertThat(row.get("BID_NO")).isEqualTo(BID_A);
    assertThat(((Timestamp) row.get("UPDATED_AT")).toLocalDateTime()).isEqualTo(SEEDED);
  }

  // 1
  @Test
  void 공고_A를_붙인_내_글을_bidNo_B로_고치면_B_카드가_되고_DB도_B다() throws Exception {
    // Given 공고 A가 붙은 내 글
    // When
    JsonNode res = data(edit(body("새 제목", true, BID_B), 1).andExpect(status().isOk()));

    // Then
    assertThat(res.path("bid").path("bidNoticeNo").asText()).isEqualTo(BID_B);
    assertThat(reread().path("bid").path("bidNoticeNo").asText()).isEqualTo(BID_B);
    assertThat(dbBidNo()).isEqualTo(BID_B);
  }

  // 2
  @Test
  void bidNo를_생략하거나_null로_고치면_공고가_빠지고_bid는_null이다() throws Exception {
    for (boolean withKey : new boolean[] {false, true}) {
      // Given 공고 A가 붙은 내 글
      jdbc.update("UPDATE post SET bid_no = ? WHERE id = ?", BID_A, POST_ID);

      // When
      JsonNode res = data(edit(body("새 제목", withKey, null), 1).andExpect(status().isOk()));

      // Then
      assertThat(res.has("bid")).isTrue();
      assertThat(res.path("bid").isNull()).isTrue();
      assertThat(dbBidNo()).isNull();
    }
  }

  // 3
  @Test
  void 같은_공고번호로_고치면_A_카드가_유지된다() throws Exception {
    // Given / When
    JsonNode res = data(edit(body("새 제목", true, BID_A), 1).andExpect(status().isOk()));

    // Then
    assertThat(res.path("bid").path("bidNoticeNo").asText()).isEqualTo(BID_A);
    assertThat(dbBidNo()).isEqualTo(BID_A);
  }

  // 4
  @Test
  void 없는_공고번호로_고치면_404이고_글은_하나도_바뀌지_않는다() throws Exception {
    // Given 공고 A가 붙은 글(10:00 삽입), 시계 11:00
    // When / Then
    edit(body("새 제목", true, MISSING), 1)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("BID_NOT_FOUND"));
    expectUntouched();
  }

  // 5
  @Test
  void 남의_글을_없는_공고번호로_고치면_403이고_글은_그대로다() throws Exception {
    // Given / When / Then
    edit(body("새 제목", true, MISSING), 2)
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    expectUntouched();
  }

  // 6
  @Test
  void 공백과_소문자_공고번호로_고치면_다듬고_대문자로_저장된다() throws Exception {
    // Given / When
    edit(body("새 제목", true, " r26bk01766517 "), 1).andExpect(status().isOk());

    // Then
    assertThat(dbBidNo()).isEqualTo(BID_B);
  }

  // 7
  @ParameterizedTest
  @ValueSource(strings = {"", "   ", "AAAAAAAAAAAAAAAAAAAAA"})
  void 공고번호가_빈_값_공백뿐_21자면_400이고_글은_그대로다(String bidNo) throws Exception {
    // Given / When / Then
    edit(body("새 제목", true, bidNo), 1)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    expectUntouched();
  }

  // 8
  @Test
  void 제목이_비고_공고도_없으면_400_제목_오류가_먼저고_글은_그대로다() throws Exception {
    // Given / When / Then
    edit(body("", true, MISSING), 1)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
        .andExpect(jsonPath("$.error.message").value("제목은 1~100자로 입력해 주세요"));
    expectUntouched();
  }
}
