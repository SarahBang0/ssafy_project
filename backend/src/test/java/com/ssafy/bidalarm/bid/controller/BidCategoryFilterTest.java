package com.ssafy.bidalarm.bid.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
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

/** BUG-1306 GET /api/bids/categories가 검색 조건으로 센 건수를 돌려준다. H2 + 고정 시계(KST 2026-12-10 10:00). */
@SpringBootTest
@AutoConfigureMockMvc
class BidCategoryFilterTest {

  private static final String URL = "/api/bids/categories";
  private static final String MID_A = "소프트웨어";
  private static final String MID_B = "시설공사";
  private static final String OPEN = "2026-12-20 10:00:00";
  private static final String CLOSED = "2026-12-01 10:00:00";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-10T01:00:00Z"), ZoneId.of("Asia/Seoul"));
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    clean();
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
  }

  private void insert(
      String bidNo, String title, String agency, Long price, String closeAt, String mid) {
    jdbc.update(
        "INSERT INTO bid (bid_no) SELECT ? WHERE NOT EXISTS (SELECT 1 FROM bid WHERE bid_no = ?)",
        bidNo,
        bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, demand_agency_name,"
            + " estimated_price, close_at, category_lrg_name, category_mid_name, raw_json,"
            + " collected_at) VALUES (?, '000', 'ACTIVE', ?, ?, ?, ?, 'ICT', ?, '{}',"
            + " '2026-12-09 10:00:00')",
        bidNo,
        title,
        agency,
        price,
        closeAt,
        mid);
  }

  private ResultActions call(String... nameValues) throws Exception {
    var request = get(URL);
    for (int i = 0; i < nameValues.length; i += 2) {
      request = request.param(nameValues[i], nameValues[i + 1]);
    }
    return mockMvc.perform(request);
  }

  private static String countOf(String mid) {
    return "$.data.groups[*].categories[?(@.name=='" + mid + "')].count";
  }

  @Test
  void 공고명_검색어에_맞는_공고만_중분류_건수에_센다() throws Exception {
    insert("B1", "정보시스템 구축", "가기관", 100L, OPEN, MID_A);
    insert("B2", "청사 보수 공사", "나기관", 100L, OPEN, MID_B);

    call("keyword", "정보")
        .andExpect(status().isOk())
        .andExpect(jsonPath(countOf(MID_A)).value(1))
        .andExpect(jsonPath(countOf(MID_B)).isEmpty());
  }

  @Test
  void 마감_지난_공고는_기본으로_안_센다() throws Exception {
    insert("B1", "마감 전", "가기관", 100L, OPEN, MID_A);
    insert("B2", "마감 후", "가기관", 100L, CLOSED, MID_A);

    call("keyword", "마감").andExpect(jsonPath(countOf(MID_A)).value(1));
  }

  @Test
  void includeClosed가_true면_마감_지난_공고도_센다() throws Exception {
    insert("B1", "마감 전", "가기관", 100L, OPEN, MID_A);
    insert("B2", "마감 후", "가기관", 100L, CLOSED, MID_A);

    call("includeClosed", "true").andExpect(jsonPath(countOf(MID_A)).value(2));
  }

  @Test
  void 수요기관명으로_좁히면_그_기관_공고만_센다() throws Exception {
    insert("B1", "공고1", "서울시청", 100L, OPEN, MID_A);
    insert("B2", "공고2", "부산시청", 100L, OPEN, MID_A);

    call("agency", "서울").andExpect(jsonPath(countOf(MID_A)).value(1));
  }

  @Test
  void 수요기관_코드가_같은_공고의_중분류만_센다() throws Exception {
    insert("B1", "공고1", "충청남도 예산군", 100L, OPEN, MID_A);
    insert("B2", "공고2", "충청남도 예산군 농업기술센터", 100L, OPEN, MID_B);
    jdbc.update("UPDATE bid_notice SET demand_agency_code = 'A1' WHERE bid_no = 'B1'");
    jdbc.update("UPDATE bid_notice SET demand_agency_code = 'B2' WHERE bid_no = 'B2'");

    call("agencyCode", "A1")
        .andExpect(jsonPath(countOf(MID_A)).value(1))
        .andExpect(jsonPath(countOf(MID_B)).isEmpty());
  }

  @Test
  void 금액_범위에_맞는_공고만_센다() throws Exception {
    insert("B1", "공고1", "가기관", 1000L, OPEN, MID_A);
    insert("B2", "공고2", "가기관", 5000L, OPEN, MID_A);
    insert("B3", "공고3", "가기관", 9000L, OPEN, MID_A);

    call("minPrice", "2000", "maxPrice", "6000").andExpect(jsonPath(countOf(MID_A)).value(1));
  }

  @Test
  void category를_줘도_다른_중분류_건수는_그대로다() throws Exception {
    insert("B1", "공고1", "가기관", 100L, OPEN, MID_A);
    insert("B2", "공고2", "가기관", 100L, OPEN, MID_B);
    insert("B3", "공고3", "가기관", 100L, OPEN, MID_B);

    call("category", MID_A)
        .andExpect(jsonPath(countOf(MID_A)).value(1))
        .andExpect(jsonPath(countOf(MID_B)).value(2));
  }

  @Test
  void 음수_금액이면_400_INVALID_INPUT이다() throws Exception {
    call("minPrice", "-1")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  @Test
  void 최소금액이_최대금액보다_크면_400_INVALID_INPUT이다() throws Exception {
    call("minPrice", "5000", "maxPrice", "1000")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  @Test
  void 검색어가_100자를_넘으면_400_INVALID_INPUT이다() throws Exception {
    call("keyword", "가".repeat(101))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  @Test
  void size와_sort가_붙어도_200이다() throws Exception {
    call("size", "0", "sort", "x").andExpect(status().isOk());
  }

  @Test
  void 조건이_없으면_마감_전_전체_공고를_센다() throws Exception {
    insert("B1", "공고1", "가기관", 100L, OPEN, MID_A);
    insert("B2", "공고2", "나기관", 100L, OPEN, MID_B);
    insert("B3", "공고3", "나기관", 100L, CLOSED, MID_B);

    call()
        .andExpect(status().isOk())
        .andExpect(jsonPath(countOf(MID_A)).value(1))
        .andExpect(jsonPath(countOf(MID_B)).value(1));
  }

  @Test
  void negotiation이_true면_협상_공고만_센다() throws Exception {
    insert("B1", "협상 공고", "가기관", 100L, OPEN, MID_A);
    insert("B2", "일반 공고", "가기관", 100L, OPEN, MID_B);
    jdbc.update("UPDATE bid_notice SET award_method_code = '낙030005' WHERE bid_no = 'B1'");
    jdbc.update("UPDATE bid_notice SET award_method_code = '낙030001' WHERE bid_no = 'B2'");

    call("negotiation", "true")
        .andExpect(jsonPath(countOf(MID_A)).value(1))
        .andExpect(jsonPath(countOf(MID_B)).isEmpty());
  }

  @Test
  void 조건에_맞지만_모두_마감된_분류는_0건으로_남는다() throws Exception {
    insert("B1", "정보시스템 구축", "가기관", 100L, CLOSED, "물품");

    call("keyword", "정보").andExpect(jsonPath(countOf("물품")).value(0));
  }
}
