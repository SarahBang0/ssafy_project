package com.ssafy.bidalarm.agency.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import java.util.LinkedHashMap;
import java.util.Map;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-REVIEW-03.1 기관 리뷰 요약 GET /api/agencies/{agencyCode}/reviews/summary. H2 + 고정 시계(KST 2026-12-05
 * 10:00).
 */
@SpringBootTest
@AutoConfigureMockMvc
class AgencyReviewSummaryTest {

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
    insertMember(1, 10, "m1@member.test", "ACTIVE");
    insertMember(2, 10, "m2@member.test", "ACTIVE");
    insertMember(6, 10, "m6@member.test", "ACTIVE");
    insertMember(7, 10, "m7@member.test", "ACTIVE");
    insertMember(3, 20, "m3@member.test", "ACTIVE");
    insertMember(5, 20, "m5@member.test", "INACTIVE");
    jdbc.update("INSERT INTO agency (code, name) VALUES ('A1', '가기관')");
    jdbc.update("INSERT INTO agency (code, name) VALUES ('B1', '나기관')");
    agencyA1 = jdbc.queryForObject("SELECT id FROM agency WHERE code = 'A1'", Long.class);
    agencyB1 = jdbc.queryForObject("SELECT id FROM agency WHERE code = 'B1'", Long.class);
    // FR-REVIEW-04.6: 요약은 확인된 리뷰만 센다. 리뷰 쓴 회사에 A1 참가 이력을 둔다.
    insertParticipation(10, "A1");
    insertParticipation(20, "A1");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void insertParticipation(long companyId, String agencyCode) {
    jdbc.update(
        "INSERT INTO company_bid_participation (company_id, bid_no, agency_code, verified_at)"
            + " VALUES (?, ?, ?, '2026-12-04 10:00:00')",
        companyId,
        "PT-" + companyId + "-" + agencyCode,
        agencyCode);
  }

  private void clean() {
    jdbc.update("DELETE FROM company_bid_participation");
    jdbc.update("DELETE FROM agency_review");
    jdbc.update("DELETE FROM agency");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertMember(long id, long companyId, String email, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, 'x', '이름', 'MEMBER', ?)",
        id,
        companyId,
        email,
        status);
  }

  private void insertReview(long id, long agencyId, long memberId, int change) {
    jdbc.update(
        "INSERT INTO agency_review (id, agency_id, member_id, rating_change, rating_payment,"
            + " rating_communication, content, created_at, updated_at)"
            + " VALUES (?, ?, ?, ?, 3, 3, '글', '2026-12-01 09:00:00', '2026-12-01 09:00:00')",
        id,
        agencyId,
        memberId,
        change);
  }

  private void insertReview(
      long id, long agencyId, long memberId, int change, int payment, int communication) {
    jdbc.update(
        "INSERT INTO agency_review (id, agency_id, member_id, rating_change, rating_payment,"
            + " rating_communication, content, created_at, updated_at)"
            + " VALUES (?, ?, ?, ?, ?, ?, '글', '2026-12-01 09:00:00', '2026-12-01 09:00:00')",
        id,
        agencyId,
        memberId,
        change,
        payment,
        communication);
  }

  private String access(long memberId, long companyId) {
    return "Bearer " + accessTokenProvider.issue(memberId, companyId, "MEMBER").token();
  }

  private ResultActions summary(String agencyCode, String authorization) throws Exception {
    var request = get("/api/agencies/" + agencyCode + "/reviews/summary");
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    return mockMvc.perform(request);
  }

  private String raw(ResultActions r) throws Exception {
    return r.andReturn().getResponse().getContentAsString();
  }

  private Map<String, Object> body(int change) {
    Map<String, Object> map = new LinkedHashMap<>();
    map.put("ratingChange", change);
    map.put("ratingPayment", 3);
    map.put("ratingCommunication", 3);
    map.put("content", "글");
    return map;
  }

  // 1
  @Test
  void 회사별로_먼저_평균을_내고_그_평균들을_평균해_소수_한_자리로_내려준다() throws Exception {
    insertReview(101, agencyA1, 1, 5);
    insertReview(102, agencyA1, 2, 1);
    insertReview(103, agencyA1, 3, 5);

    ResultActions result = summary("A1", null).andExpect(status().isOk());

    String raw = raw(result);
    JsonNode data = objectMapper.readTree(raw).path("data");
    assertThat(data.path("reviewCount").asLong()).isEqualTo(3);
    assertThat(data.path("companyCount").asLong()).isEqualTo(2);
    assertThat(raw).contains("\"change\":4.0", "\"payment\":3.0", "\"communication\":3.0");
    assertThat(raw).doesNotContain("3.7");
  }

  // 2
  @Test
  void 회사_평균은_반올림하지_않고_마지막에_한_번만_반올림한다() throws Exception {
    insertReview(101, agencyA1, 1, 1);
    insertReview(102, agencyA1, 2, 1);
    insertReview(103, agencyA1, 6, 1);
    insertReview(104, agencyA1, 7, 2);
    insertReview(105, agencyA1, 3, 2);

    ResultActions result = summary("A1", null).andExpect(status().isOk());

    assertThat(raw(result)).contains("\"change\":1.6");
  }

  // 3
  @Test
  void 회사_하나의_평균_1점25는_반올림해_1점3이다() throws Exception {
    insertReview(101, agencyA1, 1, 1);
    insertReview(102, agencyA1, 2, 1);
    insertReview(103, agencyA1, 6, 1);
    insertReview(104, agencyA1, 7, 2);

    ResultActions result = summary("A1", null).andExpect(status().isOk());

    assertThat(raw(result)).contains("\"change\":1.3");
  }

  // 1 (#771 리뷰 참고 1: 세 항목이 서로 바뀌지 않는다)
  @Test
  void 세_항목_값이_모두_다르면_항목마다_제_값의_평균이다() throws Exception {
    insertReview(101, agencyA1, 1, 1, 2, 4);

    ResultActions result = summary("A1", null).andExpect(status().isOk());

    assertThat(raw(result)).contains("\"change\":1.0", "\"payment\":2.0", "\"communication\":4.0");
  }

  // 2 (#771 리뷰 참고 2: 회사 평균이 무한소수이고 최종 값이 정확히 1.25)
  @Test
  void 회사_평균이_무한소수여도_자르지_않아_정확히_1점25인_값은_1점3이다() throws Exception {
    // 회사 10: 1·1·2 → 4/3, 회사 20: 1·2·2 → 5/3, 회사 30: 1, 회사 40: 1 → (4/3 + 5/3 + 1 + 1) / 4 = 1.25
    // 회사 평균을 소수 4자리로 자르면 (1.3333 + 1.6666 + 2) / 4 = 1.249975 → 1.2
    jdbc.update("INSERT INTO company (id, name) VALUES (30, '사아자상사')");
    jdbc.update("INSERT INTO company (id, name) VALUES (40, '차카타전기')");
    insertMember(8, 20, "m8@member.test", "ACTIVE");
    insertMember(9, 30, "m9@member.test", "ACTIVE");
    insertMember(11, 40, "m11@member.test", "ACTIVE");
    insertParticipation(30, "A1");
    insertParticipation(40, "A1");
    insertReview(101, agencyA1, 1, 1);
    insertReview(102, agencyA1, 2, 1);
    insertReview(103, agencyA1, 6, 2);
    insertReview(104, agencyA1, 3, 1);
    insertReview(105, agencyA1, 5, 2);
    insertReview(106, agencyA1, 8, 2);
    insertReview(107, agencyA1, 9, 1);
    insertReview(108, agencyA1, 11, 1);

    ResultActions result = summary("A1", null).andExpect(status().isOk());

    assertThat(raw(result)).contains("\"change\":1.3");
  }

  // 4a
  @Test
  void 리뷰_없는_기관은_개수_0과_평균_세_칸_null로_키는_있다() throws Exception {
    insertReview(101, agencyA1, 1, 5);

    ResultActions result = summary("B1", null).andExpect(status().isOk());

    JsonNode data = objectMapper.readTree(raw(result)).path("data");
    assertThat(data.path("reviewCount").asLong()).isZero();
    assertThat(data.path("companyCount").asLong()).isZero();
    JsonNode averages = data.path("averages");
    assertThat(averages.has("change")).isTrue();
    assertThat(averages.has("payment")).isTrue();
    assertThat(averages.has("communication")).isTrue();
    assertThat(averages.path("change").isNull()).isTrue();
    assertThat(averages.path("payment").isNull()).isTrue();
    assertThat(averages.path("communication").isNull()).isTrue();
  }

  // FR-REVIEW-03.4 경계
  @Test
  void 종합_평균은_항목을_먼저_반올림하지_않고_마지막에_한_번만_반올림한다() throws Exception {
    insertReview(101, agencyA1, 1, 1, 1, 1);
    insertReview(102, agencyA1, 2, 1, 1, 2);
    insertReview(103, agencyA1, 6, 1, 1, 2);
    insertReview(104, agencyA1, 7, 2, 2, 2);

    ResultActions result = summary("A1", null).andExpect(status().isOk());

    JsonNode averages = objectMapper.readTree(raw(result)).path("data").path("averages");
    assertThat(averages.path("overall").decimalValue()).isEqualByComparingTo("1.4");
  }

  // FR-REVIEW-03.4 정상
  @Test
  void 종합_평균은_회사마다_한_표로_세_항목_평균의_평균이다() throws Exception {
    insertReview(101, agencyA1, 1, 5, 5, 5);
    insertReview(102, agencyA1, 2, 5, 5, 5);
    insertReview(103, agencyA1, 6, 5, 5, 5);
    insertReview(104, agencyA1, 3, 1, 1, 1);

    ResultActions result = summary("A1", null).andExpect(status().isOk());

    JsonNode averages = objectMapper.readTree(raw(result)).path("data").path("averages");
    assertThat(averages.path("change").decimalValue()).isEqualByComparingTo("3.0");
    assertThat(averages.path("payment").decimalValue()).isEqualByComparingTo("3.0");
    assertThat(averages.path("communication").decimalValue()).isEqualByComparingTo("3.0");
    assertThat(averages.path("overall").decimalValue()).isEqualByComparingTo("3.0");
  }

  // FR-REVIEW-03.4 예외
  @Test
  void 리뷰_없는_기관은_종합_평균_키가_있고_null이다() throws Exception {
    ResultActions result = summary("B1", null).andExpect(status().isOk());

    JsonNode averages = objectMapper.readTree(raw(result)).path("data").path("averages");
    assertThat(averages.has("overall")).isTrue();
    assertThat(averages.path("overall").isNull()).isTrue();
  }

  // 4b
  @Test
  void 없는_기관은_404_AGENCY_NOT_FOUND다() throws Exception {
    summary("ZZ", null)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("AGENCY_NOT_FOUND"));
  }

  // 5
  @Test
  void 쓰고_고치고_지우면_요약이_바로_바뀐다() throws Exception {
    insertReview(101, agencyA1, 3, 3);
    assertThat(raw(summary("A1", null).andExpect(status().isOk()))).contains("\"change\":3.0");

    ResultActions created =
        mockMvc
            .perform(
                post("/api/agencies/A1/reviews")
                    .header("Authorization", access(1, 10))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body(5))))
            .andExpect(status().isCreated());
    long reviewId = objectMapper.readTree(raw(created)).path("data").path("reviewId").asLong();
    String afterWrite = raw(summary("A1", null).andExpect(status().isOk()));
    assertThat(afterWrite).contains("\"reviewCount\":2", "\"change\":4.0");

    mockMvc
        .perform(
            put("/api/reviews/" + reviewId)
                .header("Authorization", access(1, 10))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body(1))))
        .andExpect(status().isOk());
    String afterEdit = raw(summary("A1", null).andExpect(status().isOk()));
    assertThat(afterEdit).contains("\"reviewCount\":2", "\"change\":2.0");

    mockMvc
        .perform(delete("/api/reviews/" + reviewId).header("Authorization", access(1, 10)))
        .andExpect(status().is2xxSuccessful());
    String afterDelete = raw(summary("A1", null).andExpect(status().isOk()));
    assertThat(afterDelete).contains("\"reviewCount\":1", "\"companyCount\":1", "\"change\":3.0");
  }

  // 6
  @Test
  void 탈퇴한_회원의_리뷰도_평균과_개수에_들어가고_다른_기관은_섞이지_않는다() throws Exception {
    insertReview(101, agencyA1, 1, 5);
    insertReview(102, agencyA1, 3, 3);
    insertReview(103, agencyA1, 5, 1);
    insertReview(201, agencyB1, 2, 1);

    ResultActions result = summary("A1", null).andExpect(status().isOk());

    String raw = raw(result);
    JsonNode data = objectMapper.readTree(raw).path("data");
    assertThat(data.path("reviewCount").asLong()).isEqualTo(3);
    assertThat(data.path("companyCount").asLong()).isEqualTo(2);
    assertThat(raw).contains("\"change\":3.5");
  }

  // 7 (회귀 보호: 처음부터 통과할 수 있다)
  @Test
  void 만료되거나_잘못된_Access로_부르면_401이다() throws Exception {
    insertReview(101, agencyA1, 1, 5);
    Clock at0930 = Clock.fixed(Instant.parse("2026-12-05T00:30:00Z"), KST);
    String expired = new AccessTokenProvider(secret, at0930).issue(1, 10L, "OWNER").token();

    summary("A1", "Bearer " + expired)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false));
    summary("A1", "Bearer not-a-token")
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false));
  }
}
