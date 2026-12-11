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

/** FR-REVIEW-06.1 전체 리뷰 목록 GET /api/reviews. H2 + 고정 시계(KST 2026-12-05 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class ReviewListTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-05T01:00:00Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;

  @Value("${auth.jwt.secret}")
  String secret;

  long agencyA1;
  long agencyB1;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update("INSERT INTO company (id, name) VALUES (20, '라마바설비')");
    insertMember(1, 10, "owner@member.test", "홍길동", "OWNER", "ACTIVE");
    insertMember(2, 10, "member@member.test", "박둘째", "MEMBER", "ACTIVE");
    insertMember(3, 20, "third@member.test", "최셋째", "OWNER", "ACTIVE");
    insertMember(4, 10, "gone@member.test", "김탈퇴", "OWNER", "INACTIVE");
    insertMember(5, 20, "fifth@member.test", "정다섯", "MEMBER", "ACTIVE");
    jdbc.update("INSERT INTO agency (code, name) VALUES ('A1', '가기관')");
    jdbc.update("INSERT INTO agency (code, name) VALUES ('B1', '나기관')");
    agencyA1 = jdbc.queryForObject("SELECT id FROM agency WHERE code = 'A1'", Long.class);
    agencyB1 = jdbc.queryForObject("SELECT id FROM agency WHERE code = 'B1'", Long.class);
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM agency_review");
    jdbc.update("DELETE FROM agency");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertMember(
      long id, long companyId, String email, String name, String role, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, 'x', ?, ?, ?)",
        id,
        companyId,
        email,
        name,
        role,
        status);
  }

  private void insertReview(
      long id,
      long agencyId,
      long memberId,
      int change,
      int payment,
      int communication,
      String content,
      String createdAt) {
    jdbc.update(
        "INSERT INTO agency_review (id, agency_id, member_id, rating_change, rating_payment,"
            + " rating_communication, content, created_at, updated_at)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
        id,
        agencyId,
        memberId,
        change,
        payment,
        communication,
        content,
        createdAt,
        createdAt);
  }

  private String access(long memberId, long companyId, String role) {
    return accessTokenProvider.issue(memberId, companyId, role).token();
  }

  /** 09:30 발급 + 30분 = 10:00 정각 만료. 검사 시각 10:00. */
  private String expiredAccess() {
    Clock at0930 = Clock.fixed(Instant.parse("2026-12-05T00:30:00Z"), KST);
    return new AccessTokenProvider(secret, at0930).issue(1, 10L, "OWNER").token();
  }

  /** params는 이름, 값 순서로 이어 준다. authorization이 null이면 헤더 없음. */
  private ResultActions list(String authorization, String... params) throws Exception {
    MockHttpServletRequestBuilder request = get("/api/reviews");
    for (int i = 0; i < params.length; i += 2) {
      request.param(params[i], params[i + 1]);
    }
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    return mockMvc.perform(request);
  }

  private JsonNode json(ResultActions r) throws Exception {
    return objectMapper.readTree(r.andReturn().getResponse().getContentAsString());
  }

  private List<String> keys(JsonNode node) {
    List<String> keys = new ArrayList<>();
    node.fieldNames().forEachRemaining(keys::add);
    return keys;
  }

  private List<Long> reviewIds(JsonNode body) {
    List<Long> ids = new ArrayList<>();
    body.path("data").path("items").forEach(item -> ids.add(item.path("reviewId").asLong()));
    return ids;
  }

  private boolean mineByReviewId(JsonNode items, long reviewId) {
    for (JsonNode item : items) {
      if (item.path("reviewId").asLong() == reviewId) {
        return item.path("mine").asBoolean();
      }
    }
    throw new AssertionError("리뷰 " + reviewId + " 없음");
  }

  // 1
  @Test
  void 로그인_없이_부르면_두_기관의_리뷰가_최신순으로_11개_키_모양에_담겨_나온다() throws Exception {
    insertReview(101, agencyA1, 1, 4, 5, 3, "가장 오래된 글", "2026-12-01 09:00:00");
    insertReview(102, agencyB1, 3, 3, 3, 3, "나기관의 글", "2026-12-02 09:00:00");
    insertReview(103, agencyA1, 2, 5, 5, 5, "가장 새 글", "2026-12-03 09:00:00");

    ResultActions result = list(null).andExpect(status().isOk());

    JsonNode body = json(result);
    assertThat(body.path("success").asBoolean()).isTrue();
    JsonNode data = body.path("data");
    assertThat(reviewIds(body)).containsExactly(103L, 102L, 101L);
    assertThat(data.path("page").asInt()).isEqualTo(1);
    assertThat(data.path("size").asInt()).isEqualTo(20);
    assertThat(data.path("totalCount").asLong()).isEqualTo(3);
    JsonNode first = data.path("items").get(0);
    assertThat(keys(first))
        .containsExactly(
            "reviewId",
            "agencyCode",
            "agencyName",
            "ratingChange",
            "ratingPayment",
            "ratingCommunication",
            "summaryLine",
            "author",
            "mine",
            "participation",
            "createdAt",
            "updatedAt");
    assertThat(first.path("agencyCode").asText()).isEqualTo("A1");
    assertThat(first.path("agencyName").asText()).isEqualTo("가기관");
    assertThat(first.path("summaryLine").asText()).isEqualTo("가장 새 글");
    assertThat(first.path("createdAt").asText()).isEqualTo("2026-12-03T09:00:00+09:00");
    assertThat(data.path("items").get(1).path("agencyCode").asText()).isEqualTo("B1");
  }

  // 2
  @Test
  void 별점순이고_쪽_크기가_2이면_2쪽에는_별점_합이_낮은_둘이_나온다() throws Exception {
    insertReview(101, agencyA1, 1, 2, 2, 2, "합 6", "2026-12-04 09:00:00");
    insertReview(102, agencyB1, 2, 5, 5, 5, "합 15", "2026-12-01 09:00:00");
    insertReview(103, agencyA1, 3, 3, 3, 3, "합 9 오래됨", "2026-12-02 09:00:00");
    insertReview(104, agencyB1, 5, 4, 3, 2, "합 9 최신", "2026-12-03 09:00:00");

    ResultActions result =
        list(null, "sort", "rating", "size", "2", "page", "2").andExpect(status().isOk());

    JsonNode body = json(result);
    assertThat(reviewIds(body)).containsExactly(103L, 101L);
    assertThat(body.path("data").path("totalCount").asLong()).isEqualTo(4);
  }

  // 2
  @Test
  void 정렬_값이_대문자_LATEST면_400이다() throws Exception {
    insertReview(101, agencyA1, 1, 3, 3, 3, "글", "2026-12-01 09:00:00");

    list(null, "sort", "LATEST")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 3
  @Test
  void 쓴_회원이_탈퇴했으면_글쓴이는_탈퇴_표시다() throws Exception {
    insertReview(101, agencyA1, 4, 3, 3, 3, "탈퇴한 회원의 글", "2026-12-01 09:00:00");

    ResultActions result = list(null).andExpect(status().isOk());

    JsonNode author = json(result).path("data").path("items").get(0).path("author");
    assertThat(author.path("companyId").isNull()).isTrue();
    assertThat(author.path("companyName").isNull()).isTrue();
    assertThat(author.path("withdrawn").asBoolean()).isTrue();
  }

  // 3
  @Test
  void 쓴_회원이_로그인해서_보면_자기_리뷰만_mine이_true다() throws Exception {
    insertReview(101, agencyA1, 1, 3, 3, 3, "대표의 글", "2026-12-01 09:00:00");
    insertReview(102, agencyB1, 3, 3, 3, 3, "다른 회사의 글", "2026-12-02 09:00:00");

    ResultActions result = list("Bearer " + access(1, 10, "OWNER")).andExpect(status().isOk());

    JsonNode items = json(result).path("data").path("items");
    assertThat(mineByReviewId(items, 101)).isTrue();
    assertThat(mineByReviewId(items, 102)).isFalse();
  }

  // 3 (#774 리뷰 참고 1: 02.2와 같은 규칙)
  @Test
  void 탈퇴한_회원의_남은_Access로_자기가_쓴_리뷰를_봐도_mine은_false다() throws Exception {
    insertReview(101, agencyA1, 4, 3, 3, 3, "탈퇴한 회원의 글", "2026-12-01 09:00:00");

    ResultActions result = list("Bearer " + access(4, 10, "OWNER")).andExpect(status().isOk());

    assertThat(mineByReviewId(json(result).path("data").path("items"), 101)).isFalse();
  }

  // 5
  @Test
  void 리뷰가_하나도_없으면_빈_목록_200이다() throws Exception {
    ResultActions result = list(null).andExpect(status().isOk());

    JsonNode body = json(result);
    assertThat(reviewIds(body)).isEmpty();
    assertThat(body.path("data").path("totalCount").asLong()).isZero();
  }

  // 6
  @Test
  void 만료된_Access로_전체_목록을_부르면_401이다() throws Exception {
    list("Bearer " + expiredAccess())
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false));
  }

  // 6 (회귀 보호: 한 건 조회는 만들지 않고 로그인 없이는 계속 막혀 있다)
  @Test
  void 로그인_없이_리뷰_한_건_조회는_401이다() throws Exception {
    mockMvc
        .perform(get("/api/reviews/5"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false));
  }
}
