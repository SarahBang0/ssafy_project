package com.ssafy.bidalarm.agency.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-REVIEW-04.3 회사 참가 이력과 리뷰 응답 participation. H2 + 고정 시계(KST 2026-12-05 10:00). 케이스 번호는
 * docs/tdd/FR-REVIEW-04/FR-REVIEW-04.3.md 표.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AgencyReviewParticipationTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String BUSINESS_NO = "123-45-67890";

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
    jdbc.update("INSERT INTO company (id, name, business_no) VALUES (10, '가나다건설', ?)", BUSINESS_NO);
    jdbc.update("INSERT INTO company (id, name) VALUES (20, '라마바설비')");
    insertMember(1, 10, "owner@member.test", "홍길동", "OWNER", "ACTIVE");
    insertMember(2, 10, "member@member.test", "박둘째", "MEMBER", "ACTIVE");
    insertMember(3, 20, "third@member.test", "최셋째", "OWNER", "ACTIVE");
    insertMember(4, 10, "gone@member.test", "김탈퇴", "OWNER", "INACTIVE");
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
    jdbc.update("DELETE FROM company_bid_participation");
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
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

  private void insertReview(long id, long agencyId, long memberId) {
    jdbc.update(
        "INSERT INTO agency_review (id, agency_id, member_id, rating_change, rating_payment,"
            + " rating_communication, content, created_at, updated_at)"
            + " VALUES (?, ?, ?, 3, 3, 3, '글', '2026-12-01 09:00:00', '2026-12-01 09:00:00')",
        id,
        agencyId,
        memberId);
  }

  /** 공고 한 차수. openAt이 null이면 개찰 시각 없음. */
  private void insertNotice(String bidNo, String ord, String title, String openAt) {
    jdbc.update("MERGE INTO bid (bid_no) KEY (bid_no) VALUES (?)", bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, open_at, raw_json, collected_at)"
            + " VALUES (?, ?, 'ACTIVE', ?, ?, '{}', '2026-12-04 10:00:00')",
        bidNo,
        ord,
        title,
        openAt);
  }

  private void insertParticipation(long companyId, String bidNo, String agencyCode) {
    jdbc.update(
        "INSERT INTO company_bid_participation (company_id, bid_no, agency_code, verified_at)"
            + " VALUES (?, ?, ?, '2026-12-04 10:00:00')",
        companyId,
        bidNo,
        agencyCode);
  }

  private String access(long memberId, long companyId, String role) {
    return accessTokenProvider.issue(memberId, companyId, role).token();
  }

  private JsonNode json(ResultActions r) throws Exception {
    return objectMapper.readTree(r.andReturn().getResponse().getContentAsString());
  }

  private JsonNode listA1() throws Exception {
    return json(mockMvc.perform(get("/api/agencies/A1/reviews")).andExpect(status().isOk()));
  }

  private JsonNode itemOf(JsonNode listBody, long reviewId) {
    for (JsonNode item : listBody.path("data").path("items")) {
      if (item.path("reviewId").asLong() == reviewId) {
        return item;
      }
    }
    throw new AssertionError("리뷰 " + reviewId + " 없음");
  }

  private JsonNode participationOf(long reviewId) throws Exception {
    JsonNode item = itemOf(listA1(), reviewId);
    assertThat(item.has("participation")).as("participation 키").isTrue();
    return item.path("participation");
  }

  // 1
  @Test
  void 같은_회사_같은_공고_이력을_두_번_넣으면_두_번째는_UNIQUE_위반이다() {
    insertNotice("20261201-001", "000", "공고", "2026-12-10 10:00:00");
    insertParticipation(10, "20261201-001", "A1");

    assertThatThrownBy(() -> insertParticipation(10, "20261201-001", "A1"))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  // 2
  @Test
  void 이_기관_이력_1건이_있는_회사_회원의_리뷰는_최신_차수_제목의_participation을_담는다() throws Exception {
    insertNotice("20261201-001", "000", "옛 제목", "2026-12-10 10:00:00");
    insertNotice("20261201-001", "001", "정정된 제목", "2026-12-10 10:00:00");
    insertParticipation(10, "20261201-001", "A1");
    insertReview(101, agencyA1, 1);

    JsonNode p = participationOf(101);

    assertThat(p.path("bidNo").asText()).isEqualTo("20261201-001");
    assertThat(p.path("bidTitle").asText()).isEqualTo("정정된 제목");
    assertThat(p.path("otherCount").asInt()).isZero();
  }

  // 3
  @Test
  void 이력이_없는_회사의_리뷰는_participation_키가_있고_null이다() throws Exception {
    insertReview(101, agencyA1, 3);

    JsonNode p = participationOf(101);

    assertThat(p.isNull()).isTrue();
  }

  // 4
  @Test
  void 같은_회사_다른_회원의_리뷰도_같은_participation을_담는다() throws Exception {
    insertNotice("20261201-001", "000", "공고", "2026-12-10 10:00:00");
    insertParticipation(10, "20261201-001", "A1");
    insertReview(101, agencyA1, 1);
    insertReview(102, agencyA1, 2);

    JsonNode first = participationOf(101);
    JsonNode second = participationOf(102);

    assertThat(first.path("bidNo").asText()).isEqualTo("20261201-001");
    assertThat(second).isEqualTo(first);
  }

  // 5
  @Test
  void 다른_기관_코드의_이력만_있으면_participation은_null이다() throws Exception {
    insertNotice("20261201-001", "000", "공고", "2026-12-10 10:00:00");
    insertParticipation(10, "20261201-001", "B1");
    insertReview(101, agencyA1, 1);

    JsonNode p = participationOf(101);

    assertThat(p.isNull()).isTrue();
  }

  // 6
  @Test
  void 개찰_시각이_다른_이력_둘과_NULL_하나면_가장_늦은_공고가_배지이고_otherCount는_2다() throws Exception {
    insertNotice("20261201-001", "000", "이른 공고", "2026-12-08 10:00:00");
    insertNotice("20261201-002", "000", "늦은 공고", "2026-12-12 10:00:00");
    insertNotice("20261201-003", "000", "개찰 미정 공고", null);
    insertParticipation(10, "20261201-001", "A1");
    insertParticipation(10, "20261201-002", "A1");
    insertParticipation(10, "20261201-003", "A1");
    insertReview(101, agencyA1, 1);

    JsonNode p = participationOf(101);

    assertThat(p.path("bidNo").asText()).isEqualTo("20261201-002");
    assertThat(p.path("bidTitle").asText()).isEqualTo("늦은 공고");
    assertThat(p.path("otherCount").asInt()).isEqualTo(2);
  }

  // 7
  @Test
  void 개찰_시각이_같은_이력_둘이면_공고번호가_작은_공고가_배지다() throws Exception {
    insertNotice("20261201-002", "000", "번호 큰 공고", "2026-12-10 10:00:00");
    insertNotice("20261201-001", "000", "번호 작은 공고", "2026-12-10 10:00:00");
    insertParticipation(10, "20261201-002", "A1");
    insertParticipation(10, "20261201-001", "A1");
    insertReview(101, agencyA1, 1);

    JsonNode p = participationOf(101);

    assertThat(p.path("bidNo").asText()).isEqualTo("20261201-001");
    assertThat(p.path("otherCount").asInt()).isEqualTo(1);
  }

  // 8
  @Test
  void 이력_공고가_bid_notice에_없으면_배지로_고르지_않고_otherCount에만_센다() throws Exception {
    insertNotice("20261201-001", "000", "있는 공고", "2026-12-10 10:00:00");
    insertParticipation(10, "20261201-001", "A1");
    insertParticipation(10, "20261201-999", "A1");
    insertReview(101, agencyA1, 1);

    JsonNode p = participationOf(101);

    assertThat(p.path("bidNo").asText()).isEqualTo("20261201-001");
    assertThat(p.path("otherCount").asInt()).isEqualTo(1);
  }

  // 8 (#1503 리뷰 참고: 공고가 없는 이력뿐이면 고를 배지가 없다)
  @Test
  void 이력이_bid_notice에_없는_공고_하나뿐이면_participation은_null이다() throws Exception {
    insertParticipation(10, "20261201-999", "A1");
    insertReview(101, agencyA1, 1);

    JsonNode p = participationOf(101);

    assertThat(p.isNull()).isTrue();
  }

  // 1 (#1503 리뷰 참고: 회사를 지우면 이력도 함께 지운다)
  @Test
  void 회사를_지우면_그_회사의_참가_이력도_지워진다() {
    jdbc.update("INSERT INTO company (id, name) VALUES (30, '지울회사')");
    insertParticipation(30, "20261201-001", "A1");

    jdbc.update("DELETE FROM company WHERE id = 30");

    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM company_bid_participation WHERE company_id = 30",
                Integer.class))
        .isZero();
  }

  // 9
  @Test
  void 공고_최신_차수의_기관_코드가_달라져도_저장한_기관_코드의_리뷰에서_확인된다() throws Exception {
    insertNotice("20261201-001", "000", "정정 전", "2026-12-10 10:00:00");
    insertNotice("20261201-001", "001", "정정 후", "2026-12-10 10:00:00");
    jdbc.update(
        "UPDATE bid_notice SET demand_agency_code = 'B1', notice_agency_code = 'B1'"
            + " WHERE bid_no = '20261201-001' AND bid_ord = '001'");
    insertParticipation(10, "20261201-001", "A1");
    insertReview(101, agencyA1, 1);

    JsonNode p = participationOf(101);

    assertThat(p.path("bidNo").asText()).isEqualTo("20261201-001");
  }

  // 10
  @Test
  void 탈퇴한_회원의_리뷰는_글쓴이가_가려져도_그_회사의_이력을_담는다() throws Exception {
    insertNotice("20261201-001", "000", "공고", "2026-12-10 10:00:00");
    insertParticipation(10, "20261201-001", "A1");
    insertReview(101, agencyA1, 4);

    JsonNode item = itemOf(listA1(), 101);

    assertThat(item.path("author").path("companyId").isNull()).isTrue();
    assertThat(item.path("participation").path("bidNo").asText()).isEqualTo("20261201-001");
  }

  // 11
  @Test
  void 리뷰를_쓴_응답에도_participation이_있다() throws Exception {
    insertNotice("20261201-001", "000", "공고", "2026-12-10 10:00:00");
    insertParticipation(10, "20261201-001", "A1");
    Map<String, Object> request =
        Map.of("ratingChange", 4, "ratingPayment", 5, "ratingCommunication", 3, "content", "좋아요");

    ResultActions result =
        mockMvc
            .perform(
                post("/api/agencies/A1/reviews")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request))
                    .header("Authorization", "Bearer " + access(1, 10, "OWNER")))
            .andExpect(status().isCreated());

    JsonNode data = json(result).path("data");
    assertThat(data.has("participation")).isTrue();
    assertThat(data.path("participation").path("bidNo").asText()).isEqualTo("20261201-001");
  }

  // 11
  @Test
  void 리뷰를_고친_응답에도_participation이_있다() throws Exception {
    insertNotice("20261201-001", "000", "공고", "2026-12-10 10:00:00");
    insertParticipation(10, "20261201-001", "A1");
    insertReview(101, agencyA1, 1);
    Map<String, Object> request =
        Map.of("ratingChange", 2, "ratingPayment", 2, "ratingCommunication", 2, "content", "고침");

    ResultActions result =
        mockMvc
            .perform(
                put("/api/reviews/101")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request))
                    .header("Authorization", "Bearer " + access(1, 10, "OWNER")))
            .andExpect(status().isOk());

    JsonNode data = json(result).path("data");
    assertThat(data.has("participation")).isTrue();
    assertThat(data.path("participation").path("bidNo").asText()).isEqualTo("20261201-001");
  }

  // 12
  @Test
  void 전체_리뷰_목록은_줄마다_그_줄_기관의_이력으로_participation을_담는다() throws Exception {
    insertNotice("20261201-001", "000", "가기관 공고", "2026-12-10 10:00:00");
    insertNotice("20261201-002", "000", "나기관 공고", "2026-12-11 10:00:00");
    insertParticipation(10, "20261201-001", "A1");
    insertParticipation(10, "20261201-002", "B1");
    insertReview(101, agencyA1, 1);
    insertReview(102, agencyB1, 1);

    JsonNode body = json(mockMvc.perform(get("/api/reviews")).andExpect(status().isOk()));

    assertThat(itemOf(body, 101).path("participation").path("bidNo").asText())
        .isEqualTo("20261201-001");
    assertThat(itemOf(body, 102).path("participation").path("bidNo").asText())
        .isEqualTo("20261201-002");
  }

  // 13
  @Test
  void 응답_본문에_회사_사업자번호가_없다() throws Exception {
    insertNotice("20261201-001", "000", "공고", "2026-12-10 10:00:00");
    insertParticipation(10, "20261201-001", "A1");
    insertReview(101, agencyA1, 1);

    String raw =
        mockMvc
            .perform(get("/api/agencies/A1/reviews"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();

    assertThat(raw).contains("participation").contains("20261201-001");
    assertThat(raw).doesNotContain(BUSINESS_NO, BUSINESS_NO.replace("-", ""));
  }
}
