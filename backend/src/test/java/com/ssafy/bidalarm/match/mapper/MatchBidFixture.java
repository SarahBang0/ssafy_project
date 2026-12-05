package com.ssafy.bidalarm.match.mapper;

import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;

/** 맞춤 테스트용 INSERT 도우미 (bid·bid_notice). */
class MatchBidFixture {

  private final JdbcTemplate jdbc;

  MatchBidFixture(DataSource dataSource) {
    this.jdbc = new JdbcTemplate(dataSource);
  }

  void clear() {
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
  }

  /** 차수 한 행. 마감·낙찰방법·중분류는 null 가능. */
  void insert(
      String bidNo,
      String bidOrd,
      String status,
      String title,
      String closeAt,
      String awardMethodCode,
      String categoryMidName) {
    jdbc.update(
        "INSERT INTO bid (bid_no) SELECT ? WHERE NOT EXISTS (SELECT 1 FROM bid WHERE bid_no = ?)",
        bidNo,
        bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, close_at, award_method_code,"
            + " category_mid_name, raw_json, collected_at)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?, '{}', '2026-11-28 10:00:00')",
        bidNo,
        bidOrd,
        status,
        title,
        closeAt,
        awardMethodCode,
        categoryMidName);
  }

  /** 수요기관명이 있는 공고 (마감·낙찰방법 없음). */
  void insertWithAgency(String bidNo, String title, String demandAgencyName) {
    insert(bidNo, "000", "ACTIVE", title, null);
    jdbc.update(
        "UPDATE bid_notice SET demand_agency_name = ? WHERE bid_no = ? AND bid_ord = '000'",
        demandAgencyName,
        bidNo);
  }

  /** 추정가격·배정예산이 있는 공고 (둘 다 null 가능, 마감 없음). */
  void insertWithAmount(String bidNo, String title, Long estimatedPrice, Long budgetAmount) {
    insert(bidNo, "000", "ACTIVE", title, null);
    jdbc.update(
        "UPDATE bid_notice SET estimated_price = ?, budget_amount = ?"
            + " WHERE bid_no = ? AND bid_ord = '000'",
        estimatedPrice,
        budgetAmount,
        bidNo);
  }

  /** 게시일(noticed_at)이 있는 차수 한 행 (ACTIVE·마감 없음). noticedAt은 null 가능. */
  void insertNoticed(String bidNo, String bidOrd, String title, String noticedAt) {
    insert(bidNo, bidOrd, "ACTIVE", title, null);
    jdbc.update(
        "UPDATE bid_notice SET noticed_at = ? WHERE bid_no = ? AND bid_ord = ?",
        noticedAt,
        bidNo,
        bidOrd);
  }

  /** 대분류·중분류가 있는 공고 (ACTIVE·마감 없음). 둘 다 null 가능. */
  void insertWithCategory(String bidNo, String title, String largeName, String midName) {
    insert(bidNo, "000", "ACTIVE", title, null, null, midName);
    jdbc.update(
        "UPDATE bid_notice SET category_lrg_name = ? WHERE bid_no = ? AND bid_ord = '000'",
        largeName,
        bidNo);
  }

  /** 중분류와 추정가격이 있는 공고 (ACTIVE·마감 없음). */
  void insertWithMidAndPrice(String bidNo, String title, String midName, Long estimatedPrice) {
    insert(bidNo, "000", "ACTIVE", title, null, null, midName);
    jdbc.update(
        "UPDATE bid_notice SET estimated_price = ? WHERE bid_no = ? AND bid_ord = '000'",
        estimatedPrice,
        bidNo);
  }

  /** 상태·마감·추정가격·배정예산을 함께 정한 차수 한 행 (000차). 금액은 null 가능. */
  void insertWithStatusCloseAndAmount(
      String bidNo,
      String status,
      String title,
      String closeAt,
      Long estimatedPrice,
      Long budgetAmount) {
    insert(bidNo, "000", status, title, closeAt);
    jdbc.update(
        "UPDATE bid_notice SET estimated_price = ?, budget_amount = ?"
            + " WHERE bid_no = ? AND bid_ord = '000'",
        estimatedPrice,
        budgetAmount,
        bidNo);
  }

  void insert(String bidNo, String bidOrd, String status, String title, String closeAt) {
    insert(bidNo, bidOrd, status, title, closeAt, null, null);
  }
}
