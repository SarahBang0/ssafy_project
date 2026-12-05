package com.ssafy.bidalarm.agency.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FR-REVIEW-01.3 GET /api/agencies/{code}의 진행 중 공고(openBids)·최근 공고(recentBids). 시계는 2026-12-05
 * 10:00 KST 고정.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(AgencyBidListControllerTest.FixedClockConfig.class)
class AgencyBidListControllerTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String A1 = "RV13A1";
  private static final String PREFIX = "RV13";
  private static final long COMPANY = 9301L;
  private static final long MEMBER = 9401L;

  @TestConfiguration
  static class FixedClockConfig {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-05T01:00:00Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper objectMapper;
  @Autowired AccessTokenProvider accessTokenProvider;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO agency (code, name) VALUES (?, '가기관')", A1);
    jdbc.update("INSERT INTO agency (code, name) VALUES ('RV13EMPTY', '빈기관')");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM watch WHERE company_id = ?", COMPANY);
    jdbc.update("DELETE FROM member WHERE id = ?", MEMBER);
    jdbc.update("DELETE FROM company WHERE id = ?", COMPANY);
    jdbc.update("DELETE FROM bid_notice WHERE bid_no LIKE ?", PREFIX + "%");
    jdbc.update("DELETE FROM bid WHERE bid_no LIKE ?", PREFIX + "%");
    jdbc.update("DELETE FROM agency WHERE code LIKE ?", PREFIX + "%");
  }

  /** 차수 한 행. 공고(bid)는 없으면 만든다. 시각은 "2026-12-07 10:00:00" 꼴, null이면 없음. */
  private void 차수(
      String bidNo,
      String ord,
      String status,
      String agencyCode,
      String noticeAgencyCode,
      String noticedAt,
      String closeAt) {
    jdbc.update(
        "INSERT INTO bid (bid_no) SELECT ? WHERE NOT EXISTS (SELECT 1 FROM bid WHERE bid_no = ?)",
        bidNo,
        bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, notice_kind, title,"
            + " demand_agency_code, demand_agency_name, notice_agency_code, noticed_at, close_at,"
            + " raw_json, collected_at) VALUES (?, ?, ?, '일반공고', ?, ?, '가기관', ?, ?, ?, '{}',"
            + " '2026-11-28 10:00:00')",
        bidNo,
        ord,
        status,
        "제목 " + bidNo + "-" + ord,
        agencyCode,
        noticeAgencyCode,
        noticedAt,
        closeAt);
  }

  private void 공고(String bidNo, String noticedAt, String closeAt) {
    차수(bidNo, "000", "ACTIVE", A1, null, noticedAt, closeAt);
  }

  private JsonNode 조회(String code, String authorization) throws Exception {
    MockHttpServletRequestBuilder request = get("/api/agencies/{code}", code);
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    String body =
        mockMvc
            .perform(request)
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return objectMapper.readTree(body).path("data");
  }

  private List<String> 번호들(JsonNode section) {
    List<String> nos = new ArrayList<>();
    section.path("items").forEach(i -> nos.add(i.path("bidNoticeNo").asText()));
    return nos;
  }

  private static String no(int n) {
    return PREFIX + String.format("%03d", n);
  }

  // 1
  @Test
  void 마감_전_공고만_진행_중에_마감_순으로_나오고_최근에는_마감_지난_것도_나온다() throws Exception {
    공고(no(1), "2026-12-01 09:00:00", "2026-12-07 10:00:00");
    공고(no(2), "2026-12-02 09:00:00", "2026-12-06 10:00:00");
    공고(no(3), "2026-12-03 09:00:00", "2026-12-04 10:00:00");

    JsonNode data = 조회(A1, null);

    assertThat(번호들(data.path("openBids"))).containsExactly(no(2), no(1));
    assertThat(data.path("openBids").path("totalCount").asLong()).isEqualTo(2);
    assertThat(번호들(data.path("recentBids"))).containsExactly(no(3), no(2), no(1));
    assertThat(data.path("recentBids").path("totalCount").asLong()).isEqualTo(3);
  }

  // 2
  @Test
  void 공고가_없는_기관은_두_목록이_빈_배열과_0건으로_키가_있다() throws Exception {
    JsonNode data = 조회("RV13EMPTY", null);

    for (String key : List.of("openBids", "recentBids")) {
      assertThat(data.has(key)).isTrue();
      assertThat(data.path(key).path("items").isArray()).isTrue();
      assertThat(data.path(key).path("items")).isEmpty();
      assertThat(data.path(key).path("totalCount").asLong()).isZero();
    }
  }

  // 3
  @Test
  void 마감_전_공고가_11개면_목록은_10개만_담고_전체_건수는_11이다() throws Exception {
    for (int i = 1; i <= 11; i++) {
      공고(no(i), "2026-12-01 09:00:00", String.format("2026-12-%02d 10:00:00", 6 + i % 20));
    }

    JsonNode data = 조회(A1, null);

    assertThat(data.path("openBids").path("items")).hasSize(10);
    assertThat(data.path("openBids").path("totalCount").asLong()).isEqualTo(11);
    assertThat(data.path("recentBids").path("items")).hasSize(10);
    assertThat(data.path("recentBids").path("totalCount").asLong()).isEqualTo(11);
  }

  // 4
  @Test
  void 마감이_지금_정각이면_진행_중이고_1초_전이면_최근에만_나온다() throws Exception {
    공고(no(1), "2026-12-01 09:00:00", "2026-12-05 10:00:00");
    공고(no(2), "2026-12-02 09:00:00", "2026-12-05 09:59:59");

    JsonNode data = 조회(A1, null);

    assertThat(번호들(data.path("openBids"))).containsExactly(no(1));
    assertThat(번호들(data.path("recentBids"))).containsExactlyInAnyOrder(no(1), no(2));
  }

  // 5
  @Test
  void 마감이_없는_공고는_진행_중에_들어가고_맨_끝에_온다() throws Exception {
    공고(no(1), "2026-12-01 09:00:00", null);
    공고(no(2), "2026-12-02 09:00:00", "2026-12-06 10:00:00");

    JsonNode data = 조회(A1, null);

    assertThat(번호들(data.path("openBids"))).containsExactly(no(2), no(1));
    assertThat(data.path("openBids").path("totalCount").asLong()).isEqualTo(2);
  }

  // 6
  @Test
  void 차수가_여럿이어도_한_번만_나오고_최신_차수가_취소면_두_목록에서_빠진다() throws Exception {
    차수(no(1), "000", "ACTIVE", A1, null, "2026-12-01 09:00:00", "2026-12-07 10:00:00");
    차수(no(1), "001", "ACTIVE", A1, null, "2026-12-02 09:00:00", "2026-12-08 10:00:00");
    차수(no(1), "002", "ACTIVE", A1, null, "2026-12-03 09:00:00", "2026-12-09 10:00:00");
    차수(no(2), "000", "ACTIVE", A1, null, "2026-12-01 09:00:00", "2026-12-07 10:00:00");
    차수(no(2), "001", "CANCELED", A1, null, "2026-12-02 09:00:00", "2026-12-07 10:00:00");

    JsonNode data = 조회(A1, null);

    assertThat(번호들(data.path("openBids"))).containsExactly(no(1));
    assertThat(data.path("openBids").path("totalCount").asLong()).isEqualTo(1);
    assertThat(번호들(data.path("recentBids"))).containsExactly(no(1));
    assertThat(data.path("recentBids").path("totalCount").asLong()).isEqualTo(1);
  }

  // 7
  @Test
  void 최근_공고는_첫_차수_공고일시_내림차순이고_없으면_맨_끝이다() throws Exception {
    차수(no(1), "000", "ACTIVE", A1, null, "2026-09-21 09:00:00", "2026-12-07 10:00:00");
    차수(no(1), "001", "ACTIVE", A1, null, "2026-10-16 09:00:00", "2026-12-07 10:00:00");
    차수(no(2), "000", "ACTIVE", A1, null, "2026-10-01 09:00:00", "2026-12-07 10:00:00");
    차수(no(3), "000", "ACTIVE", A1, null, null, "2026-12-07 10:00:00");

    JsonNode data = 조회(A1, null);

    assertThat(번호들(data.path("recentBids"))).containsExactly(no(2), no(1), no(3));
  }

  // 8
  @Test
  void 다른_기관_공고기관_코드만_같은_공고_옛_차수만_같은_공고는_나오지_않는다() throws Exception {
    공고(no(1), "2026-12-01 09:00:00", "2026-12-07 10:00:00");
    차수(no(2), "000", "ACTIVE", "RV13B1", null, "2026-12-01 09:00:00", "2026-12-07 10:00:00");
    차수(no(3), "000", "ACTIVE", "RV13B1", A1, "2026-12-01 09:00:00", "2026-12-07 10:00:00");
    차수(no(4), "000", "ACTIVE", A1, null, "2026-12-01 09:00:00", "2026-12-07 10:00:00");
    차수(no(4), "001", "ACTIVE", "RV13B1", null, "2026-12-02 09:00:00", "2026-12-07 10:00:00");

    JsonNode data = 조회(A1, null);

    assertThat(번호들(data.path("openBids"))).containsExactly(no(1));
    assertThat(번호들(data.path("recentBids"))).containsExactly(no(1));
    assertThat(data.path("recentBids").path("totalCount").asLong()).isEqualTo(1);
  }

  // 9
  @Test
  void 로그인_회원_회사가_찜한_공고는_watched가_true이고_비로그인은_false이다() throws Exception {
    공고(no(1), "2026-12-01 09:00:00", "2026-12-07 10:00:00");
    공고(no(2), "2026-12-02 09:00:00", "2026-12-08 10:00:00");
    jdbc.update("INSERT INTO company (id, name) VALUES (?, '가나다건설')", COMPANY);
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, 'rv13@a.com', 'unused-hash', '김철수', 'OWNER', 'ACTIVE')",
        MEMBER,
        COMPANY);
    jdbc.update(
        "INSERT INTO watch (company_id, bid_no, status, created_by, updated_by, created_at,"
            + " updated_at) VALUES (?, ?, 'NOTICE', ?, ?, '2026-11-30 09:00:00',"
            + " '2026-11-30 09:00:00')",
        COMPANY,
        no(1),
        MEMBER,
        MEMBER);
    String token = "Bearer " + accessTokenProvider.issue(MEMBER, COMPANY, "OWNER").token();

    JsonNode 로그인 = 조회(A1, token);
    JsonNode 비로그인 = 조회(A1, null);

    for (String section : List.of("openBids", "recentBids")) {
      assertThat(watched(로그인.path(section), no(1))).isTrue();
      assertThat(watched(로그인.path(section), no(2))).isFalse();
      assertThat(watched(비로그인.path(section), no(1))).isFalse();
    }
  }

  private boolean watched(JsonNode section, String bidNo) {
    for (JsonNode item : section.path("items")) {
      if (bidNo.equals(item.path("bidNoticeNo").asText())) {
        return item.path("watched").asBoolean();
      }
    }
    throw new AssertionError(bidNo + " 카드가 없다");
  }

  // 10
  @Test
  void 카드_한_줄의_키_구성이_검색_BidSummary와_같다() throws Exception {
    공고(no(1), "2026-12-01 09:00:00", "2026-12-07 10:00:00");

    JsonNode data = 조회(A1, null);

    Set<String> expected =
        new TreeSet<>(
            Set.of(
                "bidNoticeNo",
                "bidNoticeOrd",
                "title",
                "demandAgencyName",
                "estimatedPrice",
                "budgetAmount",
                "closeAt",
                "noticeKind",
                "isNegotiation",
                "watched"));
    for (String section : List.of("openBids", "recentBids")) {
      JsonNode card = data.path(section).path("items").path(0);
      Set<String> keys = new TreeSet<>();
      Iterator<String> names = card.fieldNames();
      names.forEachRemaining(keys::add);
      assertThat(keys).isEqualTo(expected);
    }
  }
}
