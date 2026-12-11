package com.ssafy.bidalarm.agency.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import java.util.LinkedHashMap;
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

/**
 * FR-REVIEW-03.2 기관 리뷰 별점 분포 GET /api/agencies/{agencyCode}/reviews/summary 의 distributions. H2 +
 * 고정 시계(KST 2026-12-05 10:00).
 */
@SpringBootTest
@AutoConfigureMockMvc
class AgencyReviewDistributionTest {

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

  long agencyA1;
  long agencyB1;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update("INSERT INTO company (id, name) VALUES (20, '라마바설비')");
    insertMember(1, 10, "m1@member.test");
    insertMember(2, 10, "m2@member.test");
    insertMember(3, 20, "m3@member.test");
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

  private void insertMember(long id, long companyId, String email) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, 'x', '이름', 'MEMBER', 'ACTIVE')",
        id,
        companyId,
        email);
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

  private JsonNode distributions(String agencyCode) throws Exception {
    String raw =
        mockMvc
            .perform(get("/api/agencies/" + agencyCode + "/reviews/summary"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return objectMapper.readTree(raw).path("data").path("distributions");
  }

  private void assertDistribution(JsonNode item, long c1, long c2, long c3, long c4, long c5) {
    assertThat(item.isObject()).isTrue();
    assertThat(item.size()).isEqualTo(5);
    assertThat(item.path("1").asLong(-1)).isEqualTo(c1);
    assertThat(item.path("2").asLong(-1)).isEqualTo(c2);
    assertThat(item.path("3").asLong(-1)).isEqualTo(c3);
    assertThat(item.path("4").asLong(-1)).isEqualTo(c4);
    assertThat(item.path("5").asLong(-1)).isEqualTo(c5);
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
  void 항목별_분포는_회사가_아니라_리뷰_개수로_센다() throws Exception {
    insertReview(101, agencyA1, 1, 5);
    insertReview(102, agencyA1, 2, 1);
    insertReview(103, agencyA1, 3, 5);

    JsonNode d = distributions("A1");

    assertDistribution(d.path("change"), 1, 0, 0, 0, 2);
    assertDistribution(d.path("payment"), 0, 0, 3, 0, 0);
    assertDistribution(d.path("communication"), 0, 0, 3, 0, 0);
  }

  // 1 (#772 리뷰 참고 1: 세 항목의 분포가 서로 바뀌지 않는다)
  @Test
  void 세_항목_값이_모두_다르면_항목마다_제_분포다() throws Exception {
    insertReview(101, agencyA1, 1, 1, 2, 4);
    insertReview(102, agencyA1, 3, 1, 2, 5);

    JsonNode d = distributions("A1");

    assertDistribution(d.path("change"), 2, 0, 0, 0, 0);
    assertDistribution(d.path("payment"), 0, 2, 0, 0, 0);
    assertDistribution(d.path("communication"), 0, 0, 0, 1, 1);
  }

  // 2
  @Test
  void 리뷰_없는_기관은_세_항목_모두_1에서_5까지_다섯_키가_0이다() throws Exception {
    insertReview(101, agencyA1, 1, 5);

    JsonNode d = distributions("B1");

    assertDistribution(d.path("change"), 0, 0, 0, 0, 0);
    assertDistribution(d.path("payment"), 0, 0, 0, 0, 0);
    assertDistribution(d.path("communication"), 0, 0, 0, 0, 0);
  }

  // 3
  @Test
  void 쓰고_고치고_지우면_분포가_바로_바뀐다() throws Exception {
    ResultActions created =
        mockMvc
            .perform(
                post("/api/agencies/A1/reviews")
                    .header("Authorization", access(1, 10))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body(5))))
            .andExpect(status().isCreated());
    long reviewId =
        objectMapper
            .readTree(created.andReturn().getResponse().getContentAsString())
            .path("data")
            .path("reviewId")
            .asLong();
    assertDistribution(distributions("A1").path("change"), 0, 0, 0, 0, 1);

    mockMvc
        .perform(
            put("/api/reviews/" + reviewId)
                .header("Authorization", access(1, 10))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body(1))))
        .andExpect(status().isOk());
    assertDistribution(distributions("A1").path("change"), 1, 0, 0, 0, 0);

    mockMvc
        .perform(delete("/api/reviews/" + reviewId).header("Authorization", access(1, 10)))
        .andExpect(status().is2xxSuccessful());
    assertDistribution(distributions("A1").path("change"), 0, 0, 0, 0, 0);
  }
}
