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

/**
 * FR-REVIEW-04.4 고를 공고 목록. H2 + 고정 시계(KST 2026-12-05 10:00). 케이스 번호는
 * docs/tdd/FR-REVIEW-04/FR-REVIEW-04.4.md 표.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ParticipationCandidatesTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String NOW = "2026-12-05 10:00:00";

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

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update("INSERT INTO company (id, name) VALUES (20, '라마바설비')");
    insertMember(1, 10, "owner@member.test", "홍길동", "ACTIVE");
    insertMember(4, 10, "gone@member.test", "김탈퇴", "INACTIVE");
    jdbc.update("INSERT INTO agency (code, name) VALUES ('A1', '가기관')");
    jdbc.update("INSERT INTO agency (code, name) VALUES ('B1', '나기관')");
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

  /** 공고 한 차수. openAt이 null이면 개찰 시각 없음. */
  private void insertNotice(
      String bidNo, String ord, String status, String agencyCode, String title, String openAt) {
    jdbc.update("MERGE INTO bid (bid_no) KEY (bid_no) VALUES (?)", bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, open_at, demand_agency_code,"
            + " raw_json, collected_at)"
            + " VALUES (?, ?, ?, ?, ?, ?, '{}', '2026-12-04 10:00:00')",
        bidNo,
        ord,
        status,
        title,
        openAt,
        agencyCode);
  }

  private void insertNotice(String bidNo, String title, String openAt) {
    insertNotice(bidNo, "000", "ACTIVE", "A1", title, openAt);
  }

  private void insertParticipation(long companyId, String bidNo) {
    jdbc.update(
        "INSERT INTO company_bid_participation (company_id, bid_no, agency_code, verified_at)"
            + " VALUES (?, ?, 'A1', '2026-12-04 10:00:00')",
        companyId,
        bidNo);
  }

  private String access(long memberId, long companyId) {
    return accessTokenProvider.issue(memberId, companyId, "OWNER").token();
  }

  private ResultActions call(String agencyCode, String token) throws Exception {
    var request = get("/api/agencies/{c}/participation-candidates", agencyCode);
    if (token != null) {
      request = request.header("Authorization", "Bearer " + token);
    }
    return mockMvc.perform(request);
  }

  private JsonNode items(String agencyCode) throws Exception {
    ResultActions r = call(agencyCode, access(1, 10)).andExpect(status().isOk());
    return objectMapper
        .readTree(r.andReturn().getResponse().getContentAsString())
        .path("data")
        .path("items");
  }

  private List<String> bidNos(JsonNode items) {
    List<String> list = new ArrayList<>();
    items.forEach(i -> list.add(i.path("bidNo").asText()));
    return list;
  }

  // 1
  @Test
  void 이_기관_개찰_끝난_공고는_항목_네_칸과_함께_개찰_시각_내림차순으로_나온다() throws Exception {
    insertNotice("20261201-001", "이른 공고", "2026-12-01 10:00:00");
    insertNotice("20261201-002", "늦은 공고", "2026-12-03 10:00:00");

    JsonNode items = items("A1");

    assertThat(bidNos(items)).containsExactly("20261201-002", "20261201-001");
    JsonNode first = items.get(0);
    assertThat(first.path("bidTitle").asText()).isEqualTo("늦은 공고");
    assertThat(first.path("openAt").asText()).isEqualTo("2026-12-03T10:00:00+09:00");
    assertThat(first.has("verified")).isTrue();
  }

  // 2
  @Test
  void 공고가_21건이면_20건만_나온다() throws Exception {
    for (int i = 1; i <= 21; i++) {
      insertNotice(String.format("20261201-%03d", i), "공고" + i, "2026-12-01 10:00:00");
    }

    JsonNode items = items("A1");

    assertThat(items.size()).isEqualTo(20);
  }

  // 3
  @Test
  void 개찰_시각이_지금이면_나오고_지금_1초_뒤와_NULL은_안_나온다() throws Exception {
    insertNotice("20261201-001", "지금 개찰", NOW);
    insertNotice("20261201-002", "1초 뒤 개찰", "2026-12-05 10:00:01");
    insertNotice("20261201-003", "개찰 미정", null);

    JsonNode items = items("A1");

    assertThat(bidNos(items)).containsExactly("20261201-001");
  }

  // 4
  @Test
  void 최신_차수가_취소공고면_안_나온다() throws Exception {
    insertNotice("20261201-001", "000", "ACTIVE", "A1", "원 공고", "2026-12-01 10:00:00");
    insertNotice("20261201-001", "001", "CANCELED", "A1", "취소", "2026-12-01 10:00:00");

    JsonNode items = items("A1");

    assertThat(items.size()).isZero();
  }

  // 5
  @Test
  void 옛_차수는_이_기관이어도_최신_차수가_다른_기관이면_안_나온다() throws Exception {
    insertNotice("20261201-001", "000", "ACTIVE", "A1", "옛 차수", "2026-12-01 10:00:00");
    insertNotice("20261201-001", "001", "ACTIVE", "B1", "정정 차수", "2026-12-01 10:00:00");

    JsonNode items = items("A1");

    assertThat(items.size()).isZero();
  }

  // 6
  @Test
  void 개찰_시각이_같으면_공고번호_오름차순이다() throws Exception {
    insertNotice("20261201-002", "번호 큰 공고", "2026-12-01 10:00:00");
    insertNotice("20261201-001", "번호 작은 공고", "2026-12-01 10:00:00");

    JsonNode items = items("A1");

    assertThat(bidNos(items)).containsExactly("20261201-001", "20261201-002");
  }

  // 7
  @Test
  void 우리_회사_이력에_있는_공고만_verified가_true다() throws Exception {
    insertNotice("20261201-001", "우리 회사 이력", "2026-12-03 10:00:00");
    insertNotice("20261201-002", "다른 회사 이력만", "2026-12-02 10:00:00");
    insertNotice("20261201-003", "이력 없음", "2026-12-01 10:00:00");
    insertParticipation(10, "20261201-001");
    insertParticipation(20, "20261201-002");

    JsonNode items = items("A1");

    assertThat(bidNos(items)).containsExactly("20261201-001", "20261201-002", "20261201-003");
    assertThat(items.get(0).path("verified").asBoolean()).isTrue();
    assertThat(items.get(1).path("verified").asBoolean()).isFalse();
    assertThat(items.get(2).path("verified").asBoolean()).isFalse();
  }

  // 8 (회귀 보호: 껍데기에서도 통과)
  @Test
  void 공고가_없으면_빈_items다() throws Exception {
    JsonNode items = items("A1");

    assertThat(items.isArray()).isTrue();
    assertThat(items.size()).isZero();
  }

  // 9
  @Test
  void 없는_기관이면_404_AGENCY_NOT_FOUND다() throws Exception {
    call("ZZ", access(1, 10))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("AGENCY_NOT_FOUND"));
  }

  // 10 (회귀 보호: 껍데기에서도 통과)
  @Test
  void Access가_없으면_401이다() throws Exception {
    call("A1", null)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 10
  @Test
  void 탈퇴한_회원의_남은_Access는_401이다() throws Exception {
    call("A1", access(4, 10))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }
}
