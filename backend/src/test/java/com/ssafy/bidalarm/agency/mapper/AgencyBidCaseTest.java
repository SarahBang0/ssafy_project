package com.ssafy.bidalarm.agency.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import java.time.LocalDateTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * FR-REVIEW-01.3 #759 리뷰: MySQL의 bid_notice.demand_agency_code는 기본 규칙(utf8mb4_0900_ai_ci)이라 'ABC' =
 * 'abc'가 참이다. H2는 대소문자를 구분해 못 잡으니, 이 테스트 동안만 그 칸을 대소문자를 안 가리는 VARCHAR_IGNORECASE로 바꿔 MySQL을 흉내 낸다.
 */
@SpringBootTest
class AgencyBidCaseTest {

  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 12, 0);

  @Autowired AgencyMapper mapper;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.execute(
        "ALTER TABLE bid_notice ALTER COLUMN demand_agency_code SET DATA TYPE VARCHAR_IGNORECASE(20)");
    jdbc.update("INSERT INTO agency (code, name) VALUES ('RVCASE', '대문자기관')");
    jdbc.update("INSERT INTO agency (code, name) VALUES ('rvcase', '소문자기관')");
    notice("RVC0001", "RVCASE");
    notice("RVC0002", "rvcase");
  }

  @AfterEach
  void tearDown() {
    clean();
    jdbc.execute(
        "ALTER TABLE bid_notice ALTER COLUMN demand_agency_code SET DATA TYPE VARCHAR(20)");
  }

  private void clean() {
    jdbc.update("DELETE FROM bid_notice WHERE bid_no LIKE 'RVC%'");
    jdbc.update("DELETE FROM bid WHERE bid_no LIKE 'RVC%'");
    jdbc.update("DELETE FROM agency WHERE code IN ('RVCASE', 'rvcase')");
  }

  private void notice(String bidNo, String code) {
    jdbc.update("INSERT INTO bid (bid_no) VALUES (?)", bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, notice_kind, title, demand_agency_code,"
            + " demand_agency_name, noticed_at, close_at, raw_json, collected_at) VALUES (?, '000',"
            + " 'ACTIVE', '일반공고', ?, ?, '기관', '2026-12-01 10:00:00', '2026-12-10 10:00:00', '{}',"
            + " '2026-12-01 10:00:00')",
        bidNo,
        "제목 " + bidNo,
        code);
  }

  @Test
  void 대소문자만_다른_기관의_공고는_진행_중_목록과_건수에_섞이지_않는다() {
    assertThat(mapper.findOpenBids("RVCASE", NOW, 10))
        .extracting(BidNotice::getBidNo)
        .containsExactly("RVC0001");
    assertThat(mapper.countOpenBids("RVCASE", NOW)).isEqualTo(1);
  }

  @Test
  void 대소문자만_다른_기관의_공고는_최근_목록과_건수에_섞이지_않는다() {
    assertThat(mapper.findRecentBids("rvcase", 10))
        .extracting(BidNotice::getBidNo)
        .containsExactly("RVC0002");
    assertThat(mapper.countRecentBids("rvcase")).isEqualTo(1);
  }
}
