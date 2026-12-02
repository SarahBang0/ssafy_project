package com.ssafy.bidalarm.match.mapper;

import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;

/** 맞춤 사전규격 테스트용 INSERT 도우미 (pre_spec). */
class MatchPreSpecFixture {

  private final JdbcTemplate jdbc;

  MatchPreSpecFixture(DataSource dataSource) {
    this.jdbc = new JdbcTemplate(dataSource);
  }

  void clear() {
    jdbc.update("DELETE FROM plan_checklist_item");
    jdbc.update("DELETE FROM watch WHERE pre_spec_no IS NOT NULL");
    jdbc.update("DELETE FROM pre_spec");
  }

  /** 모든 칸을 정하는 기본 INSERT. null 가능한 칸은 null. */
  void insert(
      String preSpecNo,
      String title,
      String demandAgencyName,
      Long budgetAmount,
      String opinionCloseAt,
      String registeredAt,
      String bidNoticeNos,
      String specDocUrl) {
    jdbc.update(
        "INSERT INTO pre_spec (pre_spec_no, title, demand_agency_name, budget_amount,"
            + " opinion_close_at, registered_at, bid_notice_nos, spec_doc_url, raw_json,"
            + " collected_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, '{}', '2026-11-28 10:00:00')",
        preSpecNo,
        title,
        demandAgencyName,
        budgetAmount,
        opinionCloseAt,
        registeredAt,
        bidNoticeNos,
        specDocUrl);
  }

  /** 사업명과 등록일만 있는 사전규격. */
  void insert(String preSpecNo, String title, String registeredAt) {
    insert(preSpecNo, title, null, null, null, registeredAt, null, null);
  }

  void insertWithBidNotices(String preSpecNo, String bidNoticeNos) {
    insert(preSpecNo, "사업", null, null, null, "2026-12-01 09:00:00", bidNoticeNos, null);
  }

  void insertWithOpinionClose(String preSpecNo, String opinionCloseAt) {
    insert(preSpecNo, "사업", null, null, opinionCloseAt, "2026-12-01 09:00:00", null, null);
  }

  void insertWithBudget(String preSpecNo, Long budgetAmount) {
    insert(preSpecNo, "사업", null, budgetAmount, null, "2026-12-01 09:00:00", null, null);
  }

  void insertWithAgency(
      String preSpecNo, String title, String demandAgencyName, String registeredAt) {
    insert(preSpecNo, title, demandAgencyName, null, null, registeredAt, null, null);
  }
}
