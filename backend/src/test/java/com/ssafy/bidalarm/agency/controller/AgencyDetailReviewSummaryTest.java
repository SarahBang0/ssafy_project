package com.ssafy.bidalarm.agency.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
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

/** FR-REVIEW-01.4 기관 상세 GET /api/agencies/{code}의 reviewSummary. H2. */
@SpringBootTest
@AutoConfigureMockMvc
class AgencyDetailReviewSummaryTest {

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;

  long agencyA1;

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
    jdbc.update("DELETE FROM bid_notice WHERE bid_no LIKE 'RV14%'");
    jdbc.update("DELETE FROM bid WHERE bid_no LIKE 'RV14%'");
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

  private void insertReview(long id, long memberId, int change) {
    jdbc.update(
        "INSERT INTO agency_review (id, agency_id, member_id, rating_change, rating_payment,"
            + " rating_communication, content, created_at, updated_at)"
            + " VALUES (?, ?, ?, ?, 3, 3, '글', '2026-12-01 09:00:00', '2026-12-01 09:00:00')",
        id,
        agencyA1,
        memberId,
        change);
  }

  private void insertReview(long id, long memberId, int change, int payment, int communication) {
    jdbc.update(
        "INSERT INTO agency_review (id, agency_id, member_id, rating_change, rating_payment,"
            + " rating_communication, content, created_at, updated_at)"
            + " VALUES (?, ?, ?, ?, ?, ?, '글', '2026-12-01 09:00:00', '2026-12-01 09:00:00')",
        id,
        agencyA1,
        memberId,
        change,
        payment,
        communication);
  }

  /** A1의 진행 중 공고 한 건 (마감이 먼 미래라 어느 시각에도 진행 중). */
  private void insertOpenNotice(String bidNo) {
    jdbc.update("INSERT INTO bid (bid_no) VALUES (?)", bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, notice_kind, title,"
            + " demand_agency_code, demand_agency_name, noticed_at, close_at,"
            + " raw_json, collected_at) VALUES (?, '000', 'ACTIVE', '일반공고', '제목', 'A1', '가기관',"
            + " '2026-12-01 09:00:00', '2099-12-31 10:00:00', '{}', '2026-12-01 10:00:00')",
        bidNo);
  }

  private String raw(String path) throws Exception {
    return mockMvc
        .perform(get(path))
        .andExpect(status().isOk())
        .andReturn()
        .getResponse()
        .getContentAsString();
  }

  // 1
  @Test
  void 상세의_reviewSummary는_리뷰_요약_API의_data와_같다() throws Exception {
    insertReview(101, 1, 5);
    insertReview(102, 2, 1);
    insertReview(103, 3, 5);

    String detailRaw = raw("/api/agencies/A1");
    String summaryRaw = raw("/api/agencies/A1/reviews/summary");

    JsonNode detailSummary = objectMapper.readTree(detailRaw).path("data").path("reviewSummary");
    JsonNode summaryData = objectMapper.readTree(summaryRaw).path("data");
    assertThat(detailSummary).isEqualTo(summaryData);
    assertThat(detailRaw).contains("\"change\":4.0");
  }

  // 2
  @Test
  void 리뷰_없는_기관의_reviewSummary는_0과_null_평균과_0_분포다() throws Exception {
    JsonNode summary =
        objectMapper.readTree(raw("/api/agencies/B1")).path("data").path("reviewSummary");

    assertThat(summary.path("reviewCount").asLong()).isZero();
    assertThat(summary.path("companyCount").asLong()).isZero();
    JsonNode averages = summary.path("averages");
    for (String key : List.of("change", "payment", "communication")) {
      assertThat(averages.has(key)).isTrue();
      assertThat(averages.path(key).isNull()).isTrue();
    }
    JsonNode distributions = summary.path("distributions");
    for (String item : List.of("change", "payment", "communication")) {
      for (String star : List.of("1", "2", "3", "4", "5")) {
        assertThat(distributions.path(item).path(star).asLong(-1)).isZero();
      }
    }
  }

  // 1 (#773 리뷰 참고 1: 로그인해서 카드가 있는 상세도 요약을 그대로 담고, 세 항목이 서로 바뀌지 않는다)
  @Test
  void 로그인하고_공고_카드가_있어도_reviewSummary는_세_항목이_제_값이다() throws Exception {
    insertOpenNotice("RV14OPEN1");
    insertReview(101, 1, 1, 2, 4);
    insertReview(102, 3, 3, 4, 5);
    String owner = "Bearer " + accessTokenProvider.issue(1, 10, "MEMBER").token();

    String body =
        mockMvc
            .perform(get("/api/agencies/A1").header("Authorization", owner))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();

    JsonNode data = objectMapper.readTree(body).path("data");
    assertThat(data.path("openBids").path("items").size()).isEqualTo(1);
    JsonNode averages = data.path("reviewSummary").path("averages");
    assertThat(averages.path("change").decimalValue()).isEqualByComparingTo("2.0");
    assertThat(averages.path("payment").decimalValue()).isEqualByComparingTo("3.0");
    assertThat(averages.path("communication").decimalValue()).isEqualByComparingTo("4.5");
  }

  // FR-REVIEW-03.4 연결
  @Test
  void 상세의_reviewSummary_averages에_종합_평균이_있다() throws Exception {
    insertReview(101, 1, 5, 4, 3);

    JsonNode averages =
        objectMapper
            .readTree(raw("/api/agencies/A1"))
            .path("data")
            .path("reviewSummary")
            .path("averages");

    assertThat(averages.path("overall").isNumber()).isTrue();
    assertThat(averages.path("overall").decimalValue()).isEqualByComparingTo("4.0");
  }

  // 3
  @Test
  void 상세_data의_키는_정확히_여덟_개이고_이_순서다() throws Exception {
    JsonNode data = objectMapper.readTree(raw("/api/agencies/A1")).path("data");

    List<String> names = new ArrayList<>();
    data.fieldNames().forEachRemaining(names::add);
    assertThat(names)
        .containsExactly(
            "agencyCode",
            "agencyName",
            "reviewSummary",
            "openBids",
            "recentBids",
            "recentYearBidCount",
            "collectedAt",
            "following"); // 01.9에서 collectedAt, 01.10에서 recentYearBidCount, FOLLOW-03.4에서 following
    // 추가
  }
}
