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
 * FR-FOLLOW-01.11 회사 작성 리뷰 GET /api/companies/{companyId}/reviews. H2 + 고정 시계(KST 2026-12-08
 * 12:00).
 */
@SpringBootTest
@AutoConfigureMockMvc
class CompanyReviewsTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final long A = 20; // 리뷰를 조회하는 회사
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
    for (int i = 1; i <= 3; i++) {
      jdbc.update("INSERT INTO agency (id, code, name) VALUES (?, ?, ?)", i, "AG" + i, "기관" + i);
    }
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM agency_review");
    jdbc.update("DELETE FROM agency");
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

  private void insertReview(long id, long agencyId, long memberId, String content, String at) {
    jdbc.update(
        "INSERT INTO agency_review (id, agency_id, member_id, rating_change, rating_payment,"
            + " rating_communication, content, created_at, updated_at)"
            + " VALUES (?, ?, ?, 2, 3, 4, ?, ?, ?)",
        id,
        agencyId,
        memberId,
        content,
        at,
        at);
  }

  private ResultActions reviews(String companyId, String accessToken, String... params)
      throws Exception {
    MockHttpServletRequestBuilder request = get("/api/companies/" + companyId + "/reviews");
    for (int i = 0; i < params.length; i += 2) {
      request.param(params[i], params[i + 1]);
    }
    if (accessToken != null) {
      request.header("Authorization", "Bearer " + accessToken);
    }
    return mockMvc.perform(request);
  }

  private ResultActions reviews(long companyId, String... params) throws Exception {
    return reviews(String.valueOf(companyId), null, params);
  }

  private JsonNode data(ResultActions result) throws Exception {
    return objectMapper
        .readTree(result.andReturn().getResponse().getContentAsString())
        .path("data");
  }

  // 1
  @Test
  void 그_회사_ACTIVE_회원이_쓴_리뷰만_번호_큰_것부터_오고_줄_키는_8개다() throws Exception {
    // Given A의 ACTIVE 둘이 같은 시각에 쓴 리뷰, 탈퇴 회원 리뷰, 다른 회사 리뷰
    insertReview(1, 1, 2, "첫째 리뷰", T);
    insertReview(2, 2, 3, "둘째 리뷰", T);
    insertReview(3, 1, 4, "탈퇴 회원 리뷰", "2026-12-05 10:00:00");
    insertReview(4, 3, 1, "다른 회사 리뷰", "2026-12-06 10:00:00");

    // When
    ResultActions result = reviews(A);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
    JsonNode items = data(result).path("items");
    assertThat(items.size()).isEqualTo(2);
    // totalCount도 같은 조건(ACTIVE · 그 회사)으로 센다 (#984 예진 리뷰 참고 1)
    assertThat(data(result).path("totalCount").asLong()).isEqualTo(2);
    assertThat(items.get(0).path("reviewId").asLong()).isEqualTo(2);
    assertThat(items.get(1).path("reviewId").asLong()).isEqualTo(1);
    assertThat(items.get(0).path("agencyCode").asText()).isEqualTo("AG2");
    assertThat(items.get(0).path("agencyName").asText()).isEqualTo("기관2");
    assertThat(items.get(0).path("ratingChange").asInt()).isEqualTo(2);
    assertThat(items.get(0).path("ratingPayment").asInt()).isEqualTo(3);
    assertThat(items.get(0).path("ratingCommunication").asInt()).isEqualTo(4);
    assertThat(items.get(0).path("summaryLine").asText()).isEqualTo("둘째 리뷰");
    assertThat(items.get(0).path("createdAt").asText()).isEqualTo("2026-12-03T10:00:00+09:00");
    List<String> keys = new ArrayList<>();
    items.get(0).fieldNames().forEachRemaining(keys::add);
    assertThat(keys)
        .containsExactlyInAnyOrder(
            "reviewId",
            "agencyCode",
            "agencyName",
            "ratingChange",
            "ratingPayment",
            "ratingCommunication",
            "summaryLine",
            "createdAt");
  }

  // 2
  @Test
  void 본문이_60자를_넘으면_summaryLine이_기관_리뷰_목록과_같다() throws Exception {
    // Given 70자 본문
    insertReview(1, 1, 2, "가".repeat(70), T);

    // When
    String mine = data(reviews(A)).path("items").get(0).path("summaryLine").asText();
    String all =
        data(mockMvc.perform(
                get("/api/reviews")
                    .header(
                        "Authorization",
                        "Bearer " + accessTokenProvider.issue(2, A, "OWNER").token())))
            .path("items")
            .get(0)
            .path("summaryLine")
            .asText();

    // Then
    assertThat(mine).isEqualTo("가".repeat(60) + "…");
    assertThat(mine).isEqualTo(all);
  }

  // 3
  @Test
  void 리뷰가_없으면_200_빈_items이다() throws Exception {
    // When
    ResultActions result = reviews(A);

    // Then
    result.andExpect(status().isOk());
    JsonNode data = data(result);
    assertThat(data.path("items").isArray()).isTrue();
    assertThat(data.path("items")).isEmpty();
  }

  // 4
  @Test
  void 리뷰_2개에_size_1_page_2면_한_줄이고_totalCount는_2다() throws Exception {
    // Given
    insertReview(1, 1, 2, "첫째", "2026-12-03 10:00:00");
    insertReview(2, 2, 2, "둘째", "2026-12-03 11:00:00");

    // When
    JsonNode data = data(reviews(A, "size", "1", "page", "2"));

    // Then
    assertThat(data.path("items").size()).isEqualTo(1);
    assertThat(data.path("items").get(0).path("reviewId").asLong()).isEqualTo(1);
    assertThat(data.path("page").asInt()).isEqualTo(2);
    assertThat(data.path("size").asInt()).isEqualTo(1);
    assertThat(data.path("totalCount").asInt()).isEqualTo(2);
  }

  // 5
  @Test
  void 탈퇴한_회사는_404_page_0은_400_만료된_Access는_401이다() throws Exception {
    // Given 어제 발급해 이미 만료된 Access
    Clock past = Clock.fixed(Instant.parse("2026-12-07T00:30:00Z"), KST);
    String expired = new AccessTokenProvider(secret, past).issue(1L, OTHER, "OWNER").token();

    // When / Then
    reviews(String.valueOf(DORMANT), null)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("COMPANY_NOT_FOUND"));
    reviews(String.valueOf(A), null, "page", "0")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    reviews(String.valueOf(A), expired)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }
}
