package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.LicenseLimitRow;
import java.time.LocalDateTime;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-BID-06.3 지역·면허 제한 읽기 (표 1·2). */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BidLimitReadMapperTest {

  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 10, 0);

  @Autowired BidLimitReadMapper mapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM bid_region_limit");
    jdbc.update("DELETE FROM bid_license_limit");
  }

  private void region(String bidNo, String bidOrd, int limitNo, String name) {
    jdbc.update(
        "INSERT INTO bid_region_limit (bid_no, bid_ord, limit_no, region_name, collected_at)"
            + " VALUES (?, ?, ?, ?, ?)",
        bidNo,
        bidOrd,
        limitNo,
        name,
        NOW);
  }

  private void license(
      String bidNo, String bidOrd, int groupNo, int limitNo, String code, String name, String ind) {
    jdbc.update(
        "INSERT INTO bid_license_limit (bid_no, bid_ord, group_no, limit_no, license_code,"
            + " license_name, permitted_industries, collected_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
        bidNo,
        bidOrd,
        groupNo,
        limitNo,
        code,
        name,
        ind,
        NOW);
  }

  @Test
  @DisplayName("[1] 지역 행이 섞여 있어도 해당 공고번호·차수의 이름만 limit_no 순으로, NULL 이름은 그대로 돌려준다")
  void 지역_이름을_limit_no_순으로_돌려준다() {
    region("A", "000", 2, "서울특별시");
    region("A", "000", 1, null);
    region("A", "001", 1, "부산광역시");
    region("B", "000", 1, "대구광역시");

    List<String> names = mapper.findRegionNames("A", "000");

    assertThat(names).containsExactly(null, "서울특별시");
  }

  @Test
  @DisplayName("[2] 면허 행이 섞여 있어도 해당 공고번호·차수만 (묶음, 순번) 순으로, 값은 그대로 돌려준다")
  void 면허_행을_묶음_순번_순으로_돌려준다() {
    license("A", "000", 2, 1, "1111", "정보통신공사업", "정보통신공사업");
    license("A", "000", 1, 2, "2222", "전기공사업", "전기공사업");
    license("A", "000", 1, 1, "3333", "소프트웨어사업자", "컴퓨터관련서비스업");
    license("A", "001", 1, 1, "4444", "다른차수", "x");
    license("B", "000", 1, 1, "5555", "다른공고", "y");

    List<LicenseLimitRow> rows = mapper.findLicenseLimits("A", "000");

    assertThat(rows)
        .containsExactly(
            new LicenseLimitRow(1, 1, "3333", "소프트웨어사업자", "컴퓨터관련서비스업"),
            new LicenseLimitRow(1, 2, "2222", "전기공사업", "전기공사업"),
            new LicenseLimitRow(2, 1, "1111", "정보통신공사업", "정보통신공사업"));
  }
}
