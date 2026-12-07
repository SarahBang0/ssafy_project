package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidChangeRow;
import com.ssafy.bidalarm.bid.domain.BidChangeType;
import java.time.LocalDateTime;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-BID-05.4 변경 행이 있는 공고번호 조회. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BidChangeReadMapperChangedTest {

  @Autowired BidChangeReadMapper mapper;
  @Autowired BidChangeMapper changeMapper;
  @Autowired DataSource dataSource;

  BidNoticeFixture fixture;

  @BeforeEach
  void setUp() {
    JdbcTemplate jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM bid_change");
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    fixture = new BidNoticeFixture(dataSource);
  }

  // 케이스 1
  @Test
  void 변경_행이_있는_공고번호만_한_번씩_돌려준다() {
    fixture.insert("R26BK0000000A", "000", "ACTIVE");
    fixture.insert("R26BK0000000A", "001", "ACTIVE");
    fixture.insert("R26BK0000000A", "002", "ACTIVE");
    fixture.insert("R26BK0000000B", "000", "ACTIVE");
    fixture.insert("R26BK0000000B", "001", "ACTIVE");
    LocalDateTime at = LocalDateTime.of(2026, 10, 20, 9, 0);
    changeMapper.insert(
        "R26BK0000000A", new BidChangeRow("001", "000", BidChangeType.CLOSE_AT, "a", "b", at));
    changeMapper.insert(
        "R26BK0000000A", new BidChangeRow("002", "001", BidChangeType.OPEN_AT, "c", "d", at));

    List<String> result =
        mapper.findChangedBidNos(List.of("R26BK0000000A", "R26BK0000000B", "R26BK0000000C"));

    assertThat(result).containsExactly("R26BK0000000A");
  }
}
