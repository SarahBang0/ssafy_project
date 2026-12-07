package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidOrdRow;
import com.ssafy.bidalarm.bid.domain.BidStatus;
import java.time.LocalDateTime;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-BID-05.2 차수 목록 조회. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BidChangeReadMapperTest {

  @Autowired BidChangeReadMapper mapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;
  BidNoticeFixture fixture;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    fixture = new BidNoticeFixture(dataSource);
  }

  @Test
  void 공고의_모든_차수를_차수_상태_등록시각으로_돌려주고_다른_공고는_섞이지_않는다() {
    fixture.insert("R26BK0000000A", "000", "ACTIVE");
    fixture.insert("R26BK0000000A", "001", "CANCELED");
    fixture.insert("R26BK0000000A", "002", "ACTIVE");
    fixture.insert("R26BK0000000B", "000", "ACTIVE");
    fixture.insert("R26BK0000000B", "001", "ACTIVE");
    setRegisteredAt("R26BK0000000A", "000", "2026-10-20 09:00:00");
    setRegisteredAt("R26BK0000000A", "002", "2026-10-25 09:00:00");
    setRegisteredAt("R26BK0000000B", "000", "2026-10-21 09:00:00");

    List<BidOrdRow> rows = mapper.findOrds("R26BK0000000A");

    assertThat(rows)
        .containsExactlyInAnyOrder(
            new BidOrdRow("000", BidStatus.ACTIVE, LocalDateTime.of(2026, 10, 20, 9, 0)),
            new BidOrdRow("001", BidStatus.CANCELED, null),
            new BidOrdRow("002", BidStatus.ACTIVE, LocalDateTime.of(2026, 10, 25, 9, 0)));
  }

  private void setRegisteredAt(String bidNo, String ord, String at) {
    jdbc.update(
        "UPDATE bid_notice SET registered_at = ? WHERE bid_no = ? AND bid_ord = ?", at, bidNo, ord);
  }
}
