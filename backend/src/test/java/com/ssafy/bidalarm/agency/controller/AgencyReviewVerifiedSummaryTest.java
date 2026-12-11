package com.ssafy.bidalarm.agency.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** FR-REVIEW-04.6 리뷰 요약은 확인된 리뷰로만. 확인된 리뷰 = 쓴 회원의 지금 회사에 이 기관 코드의 참가 이력이 있음. H2. */
@SpringBootTest
@AutoConfigureMockMvc
class AgencyReviewVerifiedSummaryTest {

  @Autowired MockMvc mockMvc;
  @Autowired ObjectMapper objectMapper;
  @Autowired JdbcTemplate jdbc;

  long agencyA1;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update("INSERT INTO company (id, name) VALUES (20, '라마바설비')");
    insertMember(1, 10, "m1@member.test", "ACTIVE");
    insertMember(2, 10, "m2@member.test", "ACTIVE");
    insertMember(3, 20, "m3@member.test", "ACTIVE");
    insertMember(5, 10, "m5@member.test", "INACTIVE");
    jdbc.update("INSERT INTO agency (code, name) VALUES ('A1', '가기관')");
    jdbc.update("INSERT INTO agency (code, name) VALUES ('B1', '나기관')");
    agencyA1 = jdbc.queryForObject("SELECT id FROM agency WHERE code = 'A1'", Long.class);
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

  private void insertMember(long id, long companyId, String email, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, 'x', '이름', 'MEMBER', ?)",
        id,
        companyId,
        email,
        status);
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

  /** 공고가 bid_notice에 없어도 되는 참가 이력. */
  private void insertParticipation(long companyId, String agencyCode) {
    jdbc.update(
        "INSERT INTO company_bid_participation (company_id, bid_no, agency_code, verified_at)"
            + " VALUES (?, ?, ?, '2026-12-04 10:00:00')",
        companyId,
        "PT-" + companyId + "-" + agencyCode,
        agencyCode);
  }

  private JsonNode json(String path) throws Exception {
    String raw =
        mockMvc
            .perform(get(path))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return objectMapper.readTree(raw).path("data");
  }

  /** 회사 10(확인됨) 회원 1·2가 5·1점, 회사 20(확인 안 됨) 회원 3이 1점. */
  private void givenVerifiedAndUnverified() {
    insertParticipation(10, "A1");
    insertReview(101, 1, 5);
    insertReview(102, 2, 1);
    insertReview(103, 3, 1);
  }

  // 1
  @Test
  void 확인된_리뷰만_평균과_회사_수에_들어가고_reviewCount는_전체다() throws Exception {
    givenVerifiedAndUnverified();

    JsonNode data = json("/api/agencies/A1/reviews/summary");

    assertThat(data.path("reviewCount").asLong()).isEqualTo(3);
    assertThat(data.path("verifiedCount").asLong()).isEqualTo(2);
    assertThat(data.path("companyCount").asLong()).isEqualTo(1);
    assertThat(data.path("averages").path("change").decimalValue()).isEqualByComparingTo("3.0");
  }

  // 2
  @Test
  void 분포의_합은_확인된_리뷰_수다() throws Exception {
    givenVerifiedAndUnverified();

    JsonNode distributions = json("/api/agencies/A1/reviews/summary").path("distributions");

    for (String item : List.of("change", "payment", "communication")) {
      long sum = 0;
      for (String star : List.of("1", "2", "3", "4", "5")) {
        sum += distributions.path(item).path(star).asLong();
      }
      assertThat(sum).as(item).isEqualTo(2);
    }
    assertThat(distributions.path("change").path("1").asLong()).isEqualTo(1);
    assertThat(distributions.path("change").path("5").asLong()).isEqualTo(1);
  }

  // 3
  @Test
  void 확인된_리뷰가_0개면_평균은_null_분포는_0이고_reviewCount는_전체다() throws Exception {
    insertParticipation(10, "B1");
    insertReview(101, 1, 5);
    insertReview(102, 3, 1);

    JsonNode data = json("/api/agencies/A1/reviews/summary");

    assertThat(data.path("reviewCount").asLong()).isEqualTo(2);
    assertThat(data.path("verifiedCount").asLong()).isZero();
    assertThat(data.path("companyCount").asLong()).isZero();
    JsonNode averages = data.path("averages");
    for (String key : List.of("change", "payment", "communication", "overall")) {
      assertThat(averages.has(key)).as(key).isTrue();
      assertThat(averages.path(key).isNull()).as(key).isTrue();
    }
    JsonNode distributions = data.path("distributions");
    for (String item : List.of("change", "payment", "communication")) {
      for (String star : List.of("1", "2", "3", "4", "5")) {
        assertThat(distributions.path(item).path(star).asLong(-1)).isZero();
      }
    }
  }

  // 4
  @Test
  void 다른_기관_이력만_있는_회사의_리뷰는_세지_않는다() throws Exception {
    insertParticipation(10, "B1");
    insertParticipation(20, "A1");
    insertReview(101, 1, 5);
    insertReview(102, 3, 2);

    JsonNode data = json("/api/agencies/A1/reviews/summary");

    assertThat(data.path("verifiedCount").asLong()).isEqualTo(1);
    assertThat(data.path("averages").path("change").decimalValue()).isEqualByComparingTo("2.0");
  }

  // 5
  @Test
  void 이력_공고가_bid_notice에_없어도_센다() throws Exception {
    Integer notices = jdbc.queryForObject("SELECT COUNT(*) FROM bid_notice", Integer.class);
    assertThat(notices).isZero();
    insertParticipation(10, "A1");
    insertReview(101, 1, 4);

    JsonNode data = json("/api/agencies/A1/reviews/summary");

    assertThat(data.path("verifiedCount").asLong()).isEqualTo(1);
    assertThat(data.path("averages").path("change").decimalValue()).isEqualByComparingTo("4.0");
  }

  // 6
  @Test
  void 기관_상세의_reviewSummary도_확인된_리뷰만_센다() throws Exception {
    givenVerifiedAndUnverified();

    JsonNode detail = json("/api/agencies/A1").path("reviewSummary");
    JsonNode summary = json("/api/agencies/A1/reviews/summary");

    assertThat(detail.path("verifiedCount").asLong()).isEqualTo(2);
    assertThat(detail.path("reviewCount").asLong()).isEqualTo(3);
    assertThat(detail.path("averages").path("change").decimalValue()).isEqualByComparingTo("3.0");
    assertThat(detail).isEqualTo(summary);
  }

  // 4·6 (#1507 리뷰 참고: 기관 상세 쿼리도 기관 코드로 거른다)
  @Test
  void 기관_상세에서도_다른_기관_이력만_있는_회사의_리뷰는_세지_않는다() throws Exception {
    insertParticipation(10, "B1");
    insertParticipation(20, "A1");
    insertReview(101, 1, 5);
    insertReview(102, 3, 2);

    JsonNode detail = json("/api/agencies/A1").path("reviewSummary");

    assertThat(detail.path("verifiedCount").asLong()).isEqualTo(1);
    assertThat(detail.path("averages").path("change").decimalValue()).isEqualByComparingTo("2.0");
  }

  // 7
  @Test
  void 탈퇴한_회원의_리뷰도_그_회사_이력이_있으면_센다() throws Exception {
    insertParticipation(10, "A1");
    insertReview(101, 5, 4);

    JsonNode data = json("/api/agencies/A1/reviews/summary");

    assertThat(data.path("verifiedCount").asLong()).isEqualTo(1);
    assertThat(data.path("averages").path("change").decimalValue()).isEqualByComparingTo("4.0");
  }
}
