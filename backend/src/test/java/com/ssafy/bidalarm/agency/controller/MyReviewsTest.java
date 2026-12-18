package com.ssafy.bidalarm.agency.controller;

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
 * FR-MYPAGE-02.3 내 리뷰 목록 GET /api/members/me/reviews. H2 + 고정 시계(KST 2026-12-18 10:00). 케이스 번호는 승인된
 * 표(1~5).
 */
@SpringBootTest
@AutoConfigureMockMvc
class MyReviewsTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final long ME = 1; // 로그인한 회원 (회사 10)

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
    for (String code : new String[] {"A1", "B1", "C1", "D1"}) {
      jdbc.update("INSERT INTO agency (code, name) VALUES (?, ?)", code, code + "기관");
    }
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM company_bid_participation");
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    jdbc.update("DELETE FROM agency_review");
    jdbc.update("DELETE FROM agency");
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

  private long agencyId(String code) {
    return jdbc.queryForObject("SELECT id FROM agency WHERE code = ?", Long.class, code);
  }

  private void insertReview(long id, String agencyCode, long memberId, int rating, String at) {
    jdbc.update(
        "INSERT INTO agency_review (id, agency_id, member_id, rating_change, rating_payment,"
            + " rating_communication, content, created_at, updated_at)"
            + " VALUES (?, ?, ?, ?, ?, ?, '리뷰 내용', ?, ?)",
        id,
        agencyId(agencyCode),
        memberId,
        rating,
        rating,
        rating,
        at,
        at);
  }

  private void insertMyReviews() {
    insertReview(1, "A1", ME, 3, "2026-12-17 10:01:00");
    insertReview(2, "B1", ME, 3, "2026-12-17 10:02:00");
    insertReview(3, "C1", ME, 3, "2026-12-17 10:03:00");
  }

  private String access(long memberId, long companyId) {
    return accessTokenProvider.issue(memberId, companyId, "OWNER").token();
  }

  private ResultActions call(String path, String accessToken, String... params) throws Exception {
    MockHttpServletRequestBuilder request = get(path);
    for (int i = 0; i < params.length; i += 2) {
      request.param(params[i], params[i + 1]);
    }
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  private ResultActions mine(String accessToken, String... params) throws Exception {
    return call("/api/members/me/reviews", accessToken, params);
  }

  private JsonNode data(ResultActions result) throws Exception {
    return objectMapper
        .readTree(result.andReturn().getResponse().getContentAsString())
        .path("data");
  }

  private List<Long> reviewIds(JsonNode data) {
    List<Long> ids = new ArrayList<>();
    data.path("items").forEach(item -> ids.add(item.path("reviewId").asLong()));
    return ids;
  }

  // 1
  @Test
  void 내_리뷰만_최신순으로_나오고_같은_초면_번호가_큰_것이_먼저이며_mine은_모두_true다() throws Exception {
    // Given 내 리뷰 3개(1·2번은 같은 초), 동료 리뷰, 다른 회사 리뷰
    insertReview(1, "A1", ME, 3, "2026-12-17 10:00:00");
    insertReview(2, "B1", ME, 3, "2026-12-17 10:00:00");
    insertReview(3, "C1", ME, 3, "2026-12-16 10:00:00");
    insertReview(4, "A1", 2, 3, "2026-12-18 09:00:00");
    insertReview(5, "A1", 3, 3, "2026-12-18 09:30:00");

    // When
    ResultActions result = mine(access(ME, 10));

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
    JsonNode data = data(result);
    assertThat(reviewIds(data)).containsExactly(2L, 1L, 3L);
    data.path("items").forEach(item -> assertThat(item.path("mine").asBoolean()).isTrue());
    assertThat(data.path("totalCount").asLong()).isEqualTo(3);
  }

  // 2
  @Test
  void 참가_확인이_된_내_리뷰는_전체_리뷰_목록의_그_리뷰와_JSON이_똑같다() throws Exception {
    // Given 회사 10의 참가 이력(A1 기관 공고)이 있는 내 리뷰
    jdbc.update(
        "INSERT INTO bid (bid_no, created_at) VALUES ('20261201-001', '2026-12-01 09:00:00')");
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, open_at, raw_json, collected_at)"
            + " VALUES ('20261201-001', '000', 'ACTIVE', '도로 보수 용역', '2026-12-10 10:00:00',"
            + " '{}', '2026-12-04 10:00:00')");
    jdbc.update(
        "INSERT INTO company_bid_participation (company_id, bid_no, agency_code, verified_at)"
            + " VALUES (10, '20261201-001', 'A1', '2026-12-04 10:00:00')");
    insertReview(101, "A1", ME, 4, "2026-12-17 10:00:00");
    String access = access(ME, 10);

    // When
    JsonNode mineItem = data(mine(access)).path("items").get(0);
    JsonNode allItem = null;
    for (JsonNode item : data(call("/api/reviews", access)).path("items")) {
      if (item.path("reviewId").asLong() == 101) {
        allItem = item;
      }
    }

    // Then
    assertThat(allItem).isNotNull();
    assertThat(mineItem.path("participation").isNull()).isFalse();
    assertThat(mineItem.path("participation").path("bidNo").asText()).isEqualTo("20261201-001");
    assertThat(mineItem).isEqualTo(allItem);
  }

  // 3
  @Test
  void sort와_q를_보내도_무시하고_최신순_전체가_나온다() throws Exception {
    // Given 평점이 높은 것이 가장 오래됨
    insertReview(1, "A1", ME, 5, "2026-12-15 10:00:00");
    insertReview(2, "B1", ME, 3, "2026-12-16 10:00:00");
    insertReview(3, "C1", ME, 1, "2026-12-17 10:00:00");

    // When
    ResultActions result = mine(access(ME, 10), "sort", "rating", "q", "없는기관");

    // Then
    result.andExpect(status().isOk());
    assertThat(reviewIds(data(result))).containsExactly(3L, 2L, 1L);
    assertThat(data(result).path("totalCount").asLong()).isEqualTo(3);
  }

  // 4
  @Test
  void 내_리뷰_3개를_size_2로_나누면_2개_1개이고_totalCount는_모두_3이다() throws Exception {
    // Given
    insertMyReviews();

    // When
    JsonNode page1 = data(mine(access(ME, 10), "size", "2", "page", "1"));
    JsonNode page2 = data(mine(access(ME, 10), "size", "2", "page", "2"));

    // Then
    assertThat(reviewIds(page1)).containsExactly(3L, 2L);
    assertThat(reviewIds(page2)).containsExactly(1L);
    assertThat(page1.path("totalCount").asLong()).isEqualTo(3);
    assertThat(page2.path("totalCount").asLong()).isEqualTo(3);
  }

  // 4
  @Test
  void 리뷰가_없으면_200_빈_items_totalCount_0이다() throws Exception {
    // Given 남의 리뷰만 있음
    insertReview(1, "A1", 2, 3, "2026-12-17 10:00:00");

    // When
    ResultActions result = mine(access(ME, 10));

    // Then
    result.andExpect(status().isOk());
    assertThat(data(result).path("items").isArray()).isTrue();
    assertThat(data(result).path("items")).isEmpty();
    assertThat(data(result).path("totalCount").asLong()).isZero();
  }

  // 5
  @Test
  void size가_0이면_400_INVALID_INPUT이다() throws Exception {
    // When / Then
    mine(access(ME, 10), "size", "0")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 5 (회귀 보호: 비로그인 401은 보안 설정만으로 이미 통과한다)
  @Test
  void 로그인하지_않으면_401_UNAUTHORIZED이다() throws Exception {
    // When / Then
    mine(null)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 5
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
