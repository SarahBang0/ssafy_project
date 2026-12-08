package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidLimits;
import com.ssafy.bidalarm.bid.domain.LicenseLimitRow;
import com.ssafy.bidalarm.bid.domain.LimitState;
import java.time.LocalDateTime;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-BID-06.3 제한 읽기 + 「제한 없음 / 아직 안 받음」 (표 3~7). 실제 H2로 서비스+매퍼를 함께 돈다. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(BidLimitReader.class)
class BidLimitReaderTest {

  private static final LocalDateTime START = LocalDateTime.of(2026, 12, 3, 8, 0);
  private static final LocalDateTime END = LocalDateTime.of(2026, 12, 3, 10, 0);
  private static final LocalDateTime INSIDE = LocalDateTime.of(2026, 12, 3, 9, 0);

  @Autowired BidLimitReader reader;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM bid_region_limit");
    jdbc.update("DELETE FROM bid_license_limit");
    jdbc.update("DELETE FROM collect_log");
  }

  private void log(String jobType, String status) {
    jdbc.update(
        "INSERT INTO collect_log (job_type, range_start, range_end, status, started_at)"
            + " VALUES (?, ?, ?, ?, ?)",
        jobType,
        START,
        END,
        status,
        END);
  }

  private void region(int limitNo, String name) {
    jdbc.update(
        "INSERT INTO bid_region_limit (bid_no, bid_ord, limit_no, region_name, collected_at)"
            + " VALUES ('A', '000', ?, ?, ?)",
        limitNo,
        name,
        END);
  }

  private void license(int groupNo, int limitNo, String code, String name, String ind) {
    jdbc.update(
        "INSERT INTO bid_license_limit (bid_no, bid_ord, group_no, limit_no, license_code,"
            + " license_name, permitted_industries, collected_at)"
            + " VALUES ('A', '000', ?, ?, ?, ?, ?, ?)",
        groupNo,
        limitNo,
        code,
        name,
        ind,
        END);
  }

  private void assertNone(BidLimits limits, LimitState expectedRegion) {
    assertThat(limits.regionState()).isEqualTo(expectedRegion);
    assertThat(limits.regionNames()).isEmpty();
  }

  @Test
  @DisplayName("[3] 지역·면허 행이 있으면 둘 다 LIMITED이고 행을 그대로 돌려준다 (구간은 안 본다)")
  void 행이_있으면_둘_다_LIMITED() {
    region(1, "서울특별시");
    license(1, 1, "3333", "소프트웨어사업자", "컴퓨터관련서비스업");

    BidLimits limits = reader.read("A", "000", null);

    assertThat(limits.regionState()).isEqualTo(LimitState.LIMITED);
    assertThat(limits.regionNames()).containsExactly("서울특별시");
    assertThat(limits.licenseState()).isEqualTo(LimitState.LIMITED);
    assertThat(limits.licenseRows())
        .containsExactly(new LicenseLimitRow(1, 1, "3333", "소프트웨어사업자", "컴퓨터관련서비스업"));
  }

  @Test
  @DisplayName("[4] 행이 없고 등록 시각이 BID_LIMIT 성공 구간 안이면 둘 다 NONE이고 목록은 비어 있다")
  void 구간_안이면_NONE() {
    log("BID_LIMIT", "SUCCESS");

    BidLimits limits = reader.read("A", "000", INSIDE);

    assertNone(limits, LimitState.NONE);
    assertThat(limits.licenseState()).isEqualTo(LimitState.NONE);
    assertThat(limits.licenseRows()).isEmpty();
  }

  @Test
  @DisplayName("[4] 행이 없고 등록 시각이 구간 시작과 같으면 둘 다 NONE")
  void 구간_시작과_같으면_NONE() {
    log("BID_LIMIT", "SUCCESS");

    BidLimits limits = reader.read("A", "000", START);

    assertThat(limits.regionState()).isEqualTo(LimitState.NONE);
    assertThat(limits.licenseState()).isEqualTo(LimitState.NONE);
  }

  @Test
  @DisplayName("[4] 행이 없고 등록 시각이 구간 끝과 같으면 둘 다 NONE")
  void 구간_끝과_같으면_NONE() {
    log("BID_LIMIT", "SUCCESS");

    BidLimits limits = reader.read("A", "000", END);

    assertThat(limits.regionState()).isEqualTo(LimitState.NONE);
    assertThat(limits.licenseState()).isEqualTo(LimitState.NONE);
  }

  @Test
  @DisplayName("[5] 그 시각을 덮는 행이 BID_LIMIT RUNNING·FAILED뿐이면 둘 다 NOT_COLLECTED")
  void 진행중_실패뿐이면_NOT_COLLECTED() {
    log("BID_LIMIT", "RUNNING");
    log("BID_LIMIT", "FAILED");

    BidLimits limits = reader.read("A", "000", INSIDE);

    assertNone(limits, LimitState.NOT_COLLECTED);
    assertThat(limits.licenseState()).isEqualTo(LimitState.NOT_COLLECTED);
    assertThat(limits.licenseRows()).isEmpty();
  }

  @Test
  @DisplayName("[5] 그 시각을 덮는 행이 BID 성공뿐이면 둘 다 NOT_COLLECTED")
  void BID_성공뿐이면_NOT_COLLECTED() {
    log("BID", "SUCCESS");

    BidLimits limits = reader.read("A", "000", INSIDE);

    assertThat(limits.regionState()).isEqualTo(LimitState.NOT_COLLECTED);
    assertThat(limits.licenseState()).isEqualTo(LimitState.NOT_COLLECTED);
  }

  @Test
  @DisplayName("[6] 행이 없고 등록 시각이 성공 구간 1초 밖이면 둘 다 NOT_COLLECTED")
  void 구간_1초_밖이면_NOT_COLLECTED() {
    log("BID_LIMIT", "SUCCESS");

    BidLimits limits = reader.read("A", "000", END.plusSeconds(1));

    assertThat(limits.regionState()).isEqualTo(LimitState.NOT_COLLECTED);
    assertThat(limits.licenseState()).isEqualTo(LimitState.NOT_COLLECTED);
  }

  @Test
  @DisplayName("[6] 행이 없고 등록 시각이 NULL이면 둘 다 NOT_COLLECTED")
  void 등록_시각이_NULL이면_NOT_COLLECTED() {
    log("BID_LIMIT", "SUCCESS");

    BidLimits limits = reader.read("A", "000", null);

    assertThat(limits.regionState()).isEqualTo(LimitState.NOT_COLLECTED);
    assertThat(limits.licenseState()).isEqualTo(LimitState.NOT_COLLECTED);
  }

  @Test
  @DisplayName("[6] 행이 없고 collect_log가 비어 있으면 둘 다 NOT_COLLECTED")
  void 수집_로그가_비면_NOT_COLLECTED() {
    BidLimits limits = reader.read("A", "000", INSIDE);

    assertThat(limits.regionState()).isEqualTo(LimitState.NOT_COLLECTED);
    assertThat(limits.licenseState()).isEqualTo(LimitState.NOT_COLLECTED);
  }

  @Test
  @DisplayName("[7] 면허 행만 있고 등록 시각이 성공 구간 안이면 지역 NONE, 면허 LIMITED")
  void 면허만_있고_구간_안이면_지역_NONE() {
    license(1, 1, "3333", "소프트웨어사업자", "컴퓨터관련서비스업");
    log("BID_LIMIT", "SUCCESS");

    BidLimits limits = reader.read("A", "000", INSIDE);

    assertThat(limits.regionState()).isEqualTo(LimitState.NONE);
    assertThat(limits.licenseState()).isEqualTo(LimitState.LIMITED);
    assertThat(limits.licenseRows()).hasSize(1);
  }

  @Test
  @DisplayName("[7] 면허 행만 있고 등록 시각이 성공 구간 밖이면 지역 NOT_COLLECTED, 면허 LIMITED")
  void 면허만_있고_구간_밖이면_지역_NOT_COLLECTED() {
    license(1, 1, "3333", "소프트웨어사업자", "컴퓨터관련서비스업");
    log("BID_LIMIT", "SUCCESS");

    BidLimits limits = reader.read("A", "000", END.plusHours(5));

    assertThat(limits.regionState()).isEqualTo(LimitState.NOT_COLLECTED);
    assertThat(limits.licenseState()).isEqualTo(LimitState.LIMITED);
  }
}
