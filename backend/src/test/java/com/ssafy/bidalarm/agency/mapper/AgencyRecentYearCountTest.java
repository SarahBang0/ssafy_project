package com.ssafy.bidalarm.agency.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * FR-REVIEW-01.10 기관의 최근 1년 공고 수(매퍼). 기준 시각 2025-12-09 10:00. 기관 코드 대소문자는 MySQL처럼 안 가리는 칸으로 바꿔 둔다.
 */
@SpringBootTest
class AgencyRecentYearCountTest {

  private static final LocalDateTime SINCE = LocalDateTime.of(2025, 12, 9, 10, 0);

  @Autowired AgencyMapper mapper;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.execute(
        "ALTER TABLE bid_notice ALTER COLUMN demand_agency_code SET DATA TYPE VARCHAR_IGNORECASE(20)");
    jdbc.update("INSERT INTO agency (code, name) VALUES ('RV110A', '가기관')");
  }

  @AfterEach
  void tearDown() {
    clean();
    jdbc.execute(
        "ALTER TABLE bid_notice ALTER COLUMN demand_agency_code SET DATA TYPE VARCHAR(20)");
  }

  private void clean() {
    jdbc.update("DELETE FROM bid_notice WHERE bid_no LIKE 'RV110%'");
    jdbc.update("DELETE FROM bid WHERE bid_no LIKE 'RV110%'");
    jdbc.update("DELETE FROM agency WHERE code IN ('RV110A', 'rv110a')");
  }

  private void notice(String bidNo, String ord, String status, String code, String noticedAt) {
    jdbc.update(
        "INSERT INTO bid (bid_no) VALUES (?) ON DUPLICATE KEY UPDATE bid_no = bid_no", bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, notice_kind, title, demand_agency_code,"
            + " demand_agency_name, noticed_at, close_at, raw_json, collected_at) VALUES (?, ?, ?,"
            + " '일반공고', ?, ?, '기관', ?, '2027-01-10 10:00:00', '{}', '2026-12-01 10:00:00')",
        bidNo,
        ord,
        status,
        "제목 " + bidNo,
        code,
        noticedAt);
  }

  // 1
  @Test
  void 공고일이_기준_이후인_공고_두_건이면_2다() {
    notice("RV110001", "000", "ACTIVE", "RV110A", "2026-06-01 09:00:00");
    notice("RV110002", "000", "ACTIVE", "RV110A", "2026-11-30 09:00:00");

    assertThat(mapper.countRecentYearBids("RV110A", SINCE)).isEqualTo(2);
  }

  // 2
  @Test
  void 공고일이_기준과_같은_시각이면_세고_1초_전이면_세지_않는다() {
    notice("RV110001", "000", "ACTIVE", "RV110A", "2025-12-09 10:00:00");
    notice("RV110002", "000", "ACTIVE", "RV110A", "2025-12-09 09:59:59");

    assertThat(mapper.countRecentYearBids("RV110A", SINCE)).isEqualTo(1);
  }

  // 3
  @Test
  void 공고일이_지금보다_뒤인_공고도_센다() {
    notice("RV110001", "000", "ACTIVE", "RV110A", "2026-12-20 09:00:00");

    assertThat(mapper.countRecentYearBids("RV110A", SINCE)).isEqualTo(1);
  }

  // 4
  @Test
  void 차수가_둘이면_최신_차수의_공고일로_한_건만_센다() {
    notice("RV110001", "000", "ACTIVE", "RV110A", "2025-11-01 09:00:00");
    notice("RV110001", "001", "ACTIVE", "RV110A", "2026-12-01 09:00:00");

    assertThat(mapper.countRecentYearBids("RV110A", SINCE)).isEqualTo(1);
  }

  // 5
  @Test
  void 최신_차수가_취소이면_세지_않는다() {
    notice("RV110001", "000", "ACTIVE", "RV110A", "2026-06-01 09:00:00");
    notice("RV110001", "001", "CANCELED", "RV110A", "2026-06-02 09:00:00");

    assertThat(mapper.countRecentYearBids("RV110A", SINCE)).isZero();
  }

  // 5
  @Test
  void 최신_차수의_공고일이_비면_세지_않는다() {
    notice("RV110002", "000", "ACTIVE", "RV110A", null);

    assertThat(mapper.countRecentYearBids("RV110A", SINCE)).isZero();
  }

  // 6
  @Test
  void 대소문자만_다른_기관의_공고는_세지_않는다() {
    notice("RV110003", "000", "ACTIVE", "rv110a", "2026-06-01 09:00:00");
    jdbc.update("INSERT INTO agency (code, name) VALUES ('rv110a', '소문자기관')");

    assertThat(mapper.countRecentYearBids("RV110A", SINCE)).isZero();
  }
}
