package com.ssafy.bidalarm.bid.mapper;

import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;

/** 매퍼 테스트용 INSERT 도우미 (bid·bid_notice). */
class BidNoticeFixture {

  private final JdbcTemplate jdbc;

  BidNoticeFixture(DataSource dataSource) {
    this.jdbc = new JdbcTemplate(dataSource);
  }

  /** 차수 한 행을 넣는다. 공고(bid)가 없으면 같이 만든다. */
  void insert(String bidNo, String bidOrd, String status) {
    ensureBid(bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, raw_json, collected_at)"
            + " VALUES (?, ?, ?, ?, '{}', '2026-11-28 10:00:00')",
        bidNo,
        bidOrd,
        status,
        "제목 " + bidNo + "-" + bidOrd);
  }

  /** 공고 종류(notice_kind)를 지정해서 넣는다. kind가 null이면 NULL. FR-DATA-02.2 */
  void insertWithKind(String bidNo, String bidOrd, String status, String kind) {
    ensureBid(bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, notice_kind, title, raw_json,"
            + " collected_at) VALUES (?, ?, ?, ?, ?, '{}', '2026-11-28 10:00:00')",
        bidNo,
        bidOrd,
        status,
        kind,
        "제목 " + bidNo + "-" + bidOrd);
  }

  /** 칸 값을 지정해서 넣는다 (케이스 1). */
  void insertFull(
      String bidNo,
      String bidOrd,
      String title,
      long estimatedPrice,
      long budgetAmount,
      String closeAt) {
    ensureBid(bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, estimated_price, budget_amount,"
            + " close_at, raw_json, collected_at) VALUES (?, ?, 'ACTIVE', ?, ?, ?, ?, '{}',"
            + " '2026-11-28 10:00:00')",
        bidNo,
        bidOrd,
        title,
        estimatedPrice,
        budgetAmount,
        closeAt);
  }

  /** 공고일시·마감일시를 지정해서 넣는다 (FR-BID-01.2). 시각은 null 가능. */
  void insertTimed(String bidNo, String bidOrd, String status, String noticedAt, String closeAt) {
    ensureBid(bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, noticed_at, close_at, raw_json,"
            + " collected_at) VALUES (?, ?, ?, ?, ?, ?, '{}', '2026-11-28 10:00:00')",
        bidNo,
        bidOrd,
        status,
        "제목 " + bidNo + "-" + bidOrd,
        noticedAt,
        closeAt);
  }

  /** 공고일시·마감·중분류를 지정해서 넣는다 (BUG-1348). 시각·중분류는 null 가능. */
  void insertTodayField(
      String bidNo,
      String bidOrd,
      String status,
      String noticedAt,
      String closeAt,
      String categoryMidName) {
    ensureBid(bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, noticed_at, close_at,"
            + " category_mid_name, raw_json, collected_at)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?, '{}', '2026-11-28 10:00:00')",
        bidNo,
        bidOrd,
        status,
        "제목 " + bidNo + "-" + bidOrd,
        noticedAt,
        closeAt,
        categoryMidName);
  }

  /** 공고일시·마감·추정가격·배정예산을 지정해서 넣는다 (FR-BID-02.2). 모두 null 가능. */
  void insertSortable(
      String bidNo,
      String bidOrd,
      String noticedAt,
      String closeAt,
      Long estimatedPrice,
      Long budgetAmount) {
    ensureBid(bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, noticed_at, close_at,"
            + " estimated_price, budget_amount, raw_json, collected_at)"
            + " VALUES (?, ?, 'ACTIVE', ?, ?, ?, ?, ?, '{}', '2026-11-28 10:00:00')",
        bidNo,
        bidOrd,
        "제목 " + bidNo + "-" + bidOrd,
        noticedAt,
        closeAt,
        estimatedPrice,
        budgetAmount);
  }

  /** 공고명·수요기관명·공고기관명을 지정해서 넣는다 (FR-BID-02.3). 기관명은 null 가능. */
  void insertText(
      String bidNo, String bidOrd, String title, String demandAgencyName, String noticeAgencyName) {
    ensureBid(bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, demand_agency_name,"
            + " notice_agency_name, raw_json, collected_at)"
            + " VALUES (?, ?, 'ACTIVE', ?, ?, ?, '{}', '2026-11-28 10:00:00')",
        bidNo,
        bidOrd,
        title,
        demandAgencyName,
        noticeAgencyName);
  }

  /** 분류·낙찰방법을 포함해 칸을 넉넉히 지정해서 넣는다 (FR-BID-02.5). status ACTIVE. */
  void insertClassified(
      String bidNo,
      String bidOrd,
      String title,
      String demandAgencyName,
      Long estimatedPrice,
      Long budgetAmount,
      String closeAt,
      String categoryLrgName,
      String categoryMidName,
      String categoryName,
      String awardMethodCode) {
    ensureBid(bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, demand_agency_name,"
            + " estimated_price, budget_amount, close_at, category_lrg_name, category_mid_name,"
            + " category_name, award_method_code, raw_json, collected_at)"
            + " VALUES (?, ?, 'ACTIVE', ?, ?, ?, ?, ?, ?, ?, ?, ?, '{}', '2026-11-28 10:00:00')",
        bidNo,
        bidOrd,
        title,
        demandAgencyName,
        estimatedPrice,
        budgetAmount,
        closeAt,
        categoryLrgName,
        categoryMidName,
        categoryName,
        awardMethodCode);
  }

  /** 상태·대분류·중분류·마감을 지정해서 넣는다 (FR-BID-02.18). 분류·마감은 null 가능. */
  void insertCategorized(
      String bidNo,
      String bidOrd,
      String status,
      String categoryLrgName,
      String categoryMidName,
      String closeAt) {
    ensureBid(bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, close_at, category_lrg_name,"
            + " category_mid_name, raw_json, collected_at)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?, '{}', '2026-11-28 10:00:00')",
        bidNo,
        bidOrd,
        status,
        "제목 " + bidNo + "-" + bidOrd,
        closeAt,
        categoryLrgName,
        categoryMidName);
  }

  /** raw_json(JSON 객체 글자)을 지정해서 넣는다 (FR-BID-03.5, D-49). */
  void insertWithRawJson(String bidNo, String bidOrd, String rawJson) {
    ensureBid(bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, raw_json, collected_at)"
            + " VALUES (?, ?, 'ACTIVE', ?, ? FORMAT JSON, '2026-11-28 10:00:00')",
        bidNo,
        bidOrd,
        "제목 " + bidNo + "-" + bidOrd,
        rawJson);
  }

  private void ensureBid(String bidNo) {
    jdbc.update(
        "INSERT INTO bid (bid_no) SELECT ? WHERE NOT EXISTS (SELECT 1 FROM bid WHERE bid_no = ?)",
        bidNo,
        bidNo);
  }
}
