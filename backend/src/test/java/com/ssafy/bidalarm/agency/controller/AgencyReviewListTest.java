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

/**
 * FR-REVIEW-02.2 기관별 리뷰 목록 GET /api/agencies/{agencyCode}/reviews. H2 + 고정 시계(KST 2026-12-05
 * 10:00).
 */
@SpringBootTest
@AutoConfigureMockMvc
class AgencyReviewListTest {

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
  private ResultActions list(String agencyCode, String authorization, String... params)
      throws Exception {
    MockHttpServletRequestBuilder request = get("/api/agencies/" + agencyCode + "/reviews");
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

  private void insertThreeReviewsOnA1() {
    insertReview(101, agencyA1, 1, 4, 5, 3, "가장 오래된 글", "2026-12-01 09:00:00");
    insertReview(102, agencyA1, 2, 3, 3, 3, "가운데 글", "2026-12-02 09:00:00");
    insertReview(103, agencyA1, 3, 5, 5, 5, "가장 새 글", "2026-12-03 09:00:00");
  }

  // 1
  @Test
  void 로그인_없이_부르면_그_기관의_리뷰만_최신순으로_19번_모양에_담겨_나온다() throws Exception {
    insertThreeReviewsOnA1();
    insertReview(201, agencyB1, 5, 1, 1, 1, "다른 기관 글", "2026-12-04 09:00:00");

    ResultActions result = list("A1", null).andExpect(status().isOk());

    JsonNode body = json(result);
    assertThat(body.path("success").asBoolean()).isTrue();
    JsonNode data = body.path("data");
    assertThat(reviewIds(body)).containsExactly(103L, 102L, 101L);
    assertThat(data.path("page").asInt()).isEqualTo(1);
    assertThat(data.path("size").asInt()).isEqualTo(20);
    assertThat(data.path("totalCount").asLong()).isEqualTo(3);
    JsonNode first = data.path("items").get(0);
    assertThat(keys(first))
        .containsExactlyInAnyOrder(
            "reviewId",
            "ratingChange",
            "ratingPayment",
            "ratingCommunication",
            "content",
            "author",
            "mine",
            "participation",
            "createdAt",
            "updatedAt");
    assertThat(first.path("createdAt").asText()).isEqualTo("2026-12-03T09:00:00+09:00");
    data.path("items").forEach(item -> assertThat(item.path("mine").asBoolean()).isFalse());
    String raw = result.andReturn().getResponse().getContentAsString();
    assertThat(raw).doesNotContain("홍길동", "박둘째", "최셋째", "member.test", "memberId");
  }

  // 2
  @Test
  void 별점순이면_별점_합이_높은_순이고_합이_같으면_최신이_앞이다() throws Exception {
    insertReview(101, agencyA1, 1, 2, 2, 2, "합 6", "2026-12-04 09:00:00");
    insertReview(102, agencyA1, 2, 5, 5, 5, "합 15", "2026-12-01 09:00:00");
    insertReview(103, agencyA1, 3, 3, 3, 3, "합 9 오래됨", "2026-12-02 09:00:00");
    insertReview(104, agencyA1, 5, 4, 3, 2, "합 9 최신", "2026-12-03 09:00:00");

    ResultActions result = list("A1", null, "sort", "rating").andExpect(status().isOk());

    assertThat(reviewIds(json(result))).containsExactly(102L, 104L, 103L, 101L);
  }

  // 3
  @Test
  void 정렬_쪽_크기가_잘못되면_400이고_sort_빈_값은_최신순_200이다() throws Exception {
    insertThreeReviewsOnA1();
    String[][] invalid = {
      {"sort", "LATEST"},
      {"sort", " latest"},
      {"sort", "rating_desc"},
      {"page", "0"},
      {"size", "0"},
      {"size", "101"},
      {"size", "abc"}
    };

    for (String[] param : invalid) {
      list("A1", null, param)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.success").value(false))
          .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    }
    ResultActions empty = list("A1", null, "sort", "").andExpect(status().isOk());
    assertThat(reviewIds(json(empty))).containsExactly(103L, 102L, 101L);
  }

  // 4
  @Test
  void 쪽_나누기에서_마지막_쪽은_남은_것만_나오고_범위_밖_쪽은_빈_목록이다() throws Exception {
    insertThreeReviewsOnA1();

    ResultActions last = list("A1", null, "size", "2", "page", "2").andExpect(status().isOk());
    ResultActions outOfRange =
        list("A1", null, "size", "2", "page", "3").andExpect(status().isOk());

    JsonNode lastBody = json(last);
    assertThat(reviewIds(lastBody)).containsExactly(101L);
    assertThat(lastBody.path("data").path("totalCount").asLong()).isEqualTo(3);
    JsonNode outBody = json(outOfRange);
    assertThat(reviewIds(outBody)).isEmpty();
    assertThat(outBody.path("data").path("totalCount").asLong()).isEqualTo(3);
  }

  // 5
  @Test
  void 리뷰_없는_기관은_빈_목록_200이고_없는_기관은_404다() throws Exception {
    insertThreeReviewsOnA1();

    ResultActions empty = list("B1", null).andExpect(status().isOk());

    JsonNode body = json(empty);
    assertThat(reviewIds(body)).isEmpty();
    assertThat(body.path("data").path("totalCount").asLong()).isZero();
    list("ZZ", null)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("AGENCY_NOT_FOUND"));
  }

  // 6
  @Test
  void 쓴_회원이_탈퇴해도_리뷰는_남고_글쓴이는_탈퇴_표시다() throws Exception {
    insertReview(101, agencyA1, 4, 3, 3, 3, "탈퇴한 회원의 글", "2026-12-01 09:00:00");
    insertReview(102, agencyA1, 1, 3, 3, 3, "현역 회원의 글", "2026-12-02 09:00:00");

    ResultActions result = list("A1", null).andExpect(status().isOk());

    JsonNode items = json(result).path("data").path("items");
    JsonNode gone = items.get(1);
    assertThat(gone.path("reviewId").asLong()).isEqualTo(101);
    assertThat(gone.path("author").path("companyId").isNull()).isTrue();
    assertThat(gone.path("author").path("companyName").isNull()).isTrue();
    assertThat(gone.path("author").path("withdrawn").asBoolean()).isTrue();
    JsonNode active = items.get(0);
    assertThat(active.path("author").path("companyId").asLong()).isEqualTo(10);
    assertThat(active.path("author").path("companyName").asText()).isEqualTo("가나다건설");
    assertThat(active.path("author").path("withdrawn").asBoolean()).isFalse();
  }

  // 7
  @Test
  void mine은_쓴_회원이_볼_때만_true이고_같은_회사_다른_회원과_탈퇴한_회원의_Access는_false다() throws Exception {
    insertReview(101, agencyA1, 1, 3, 3, 3, "대표의 글", "2026-12-01 09:00:00");
    insertReview(102, agencyA1, 3, 3, 3, 3, "다른 회사의 글", "2026-12-02 09:00:00");

    JsonNode asWriter =
        json(list("A1", "Bearer " + access(1, 10, "OWNER")).andExpect(status().isOk()))
            .path("data")
            .path("items");
    JsonNode asSameCompany =
        json(list("A1", "Bearer " + access(2, 10, "MEMBER")).andExpect(status().isOk()))
            .path("data")
            .path("items");
    JsonNode asWithdrawn =
        json(list("A1", "Bearer " + access(4, 10, "OWNER")).andExpect(status().isOk()))
            .path("data")
            .path("items");

    assertThat(mineByReviewId(asWriter, 101)).isTrue();
    assertThat(mineByReviewId(asWriter, 102)).isFalse();
    assertThat(mineByReviewId(asSameCompany, 101)).isFalse();
    assertThat(mineByReviewId(asSameCompany, 102)).isFalse();
    assertThat(mineByReviewId(asWithdrawn, 101)).isFalse();
    assertThat(mineByReviewId(asWithdrawn, 102)).isFalse();
  }

  // 5 (#768 리뷰: MySQL utf8mb4_bin은 PAD SPACE라 뒤 공백을 빼고 비교한다. H2는 원래 구분해서 회귀 보호, MySQL은 손으로 확인)
  @Test
  void 코드_뒤에_공백이_붙으면_같은_기관의_리뷰가_아니라_404다() throws Exception {
    insertThreeReviewsOnA1();

    mockMvc
        .perform(get("/api/agencies/{agencyCode}/reviews", "A1 "))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("AGENCY_NOT_FOUND"));
  }

  // 5 (#768 리뷰 참고 1: 탈퇴한 회원이 자기 리뷰를 볼 때)
  @Test
  void 탈퇴한_회원의_남은_Access로_자기가_쓴_리뷰를_봐도_mine은_false다() throws Exception {
    insertReview(101, agencyA1, 4, 3, 3, 3, "탈퇴한 회원의 글", "2026-12-01 09:00:00");

    JsonNode items =
        json(list("A1", "Bearer " + access(4, 10, "OWNER")).andExpect(status().isOk()))
            .path("data")
            .path("items");

    assertThat(mineByReviewId(items, 101)).isFalse();
  }

  private boolean mineByReviewId(JsonNode items, long reviewId) {
    for (JsonNode item : items) {
      if (item.path("reviewId").asLong() == reviewId) {
        return item.path("mine").asBoolean();
      }
    }
    throw new AssertionError("리뷰 " + reviewId + " 없음");
  }

  // 8
  @Test
  void 만료되거나_잘못된_Access로_부르면_401이다() throws Exception {
    insertThreeReviewsOnA1();

    list("A1", "Bearer " + expiredAccess())
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false));
    list("A1", "Bearer not-a-token")
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false));
  }
}
