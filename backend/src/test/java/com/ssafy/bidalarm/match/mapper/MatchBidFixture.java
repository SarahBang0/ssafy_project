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

  void insert(String bidNo, String bidOrd, String status, String title, String closeAt) {
    insert(bidNo, bidOrd, status, title, closeAt, null, null);
  }
}
