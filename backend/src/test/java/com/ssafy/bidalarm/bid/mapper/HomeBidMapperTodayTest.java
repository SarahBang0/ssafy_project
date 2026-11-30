package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.service.HomeSection;
import com.ssafy.bidalarm.bid.service.TodayBidReader;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-BID-01.2 오늘 올라온 공고 조회. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class HomeBidMapperTodayTest {

  private static final LocalDateTime TODAY_START = LocalDateTime.of(2026, 12, 3, 0, 0);
  private static final LocalDateTime TOMORROW_START = LocalDateTime.of(2026, 12, 4, 0, 0);
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 10, 0);

  private static final String A = "R26BK00000001";
  private static final String B = "R26BK00000002";
  private static final String C = "R26BK00000003";

  @Autowired HomeBidMapper mapper;
  @Autowired DataSource dataSource;

  BidNoticeFixture fixture;

  @BeforeEach
  void setUp() {
    JdbcTemplate jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    fixture = new BidNoticeFixture(dataSource);
  }

  private List<BidNotice> items(int limit) {
    return mapper.findToday(TODAY_START, TOMORROW_START, NOW, limit);
  }

  private long count() {
    return mapper.countToday(TODAY_START, TOMORROW_START, NOW);
  }

  private List<String> bidNos(List<BidNotice> list) {
    return list.stream().map(BidNotice::getBidNo).toList();
  }

  @Test
  void 첫_차수_공고일시가_오늘_0시_이상_내일_0시_미만인_공고만_나온다() {
    fixture.insertTimed(A, "000", "ACTIVE", "2026-12-03 00:00:00", null);
    fixture.insertTimed(B, "000", "ACTIVE", "2026-12-02 23:59:59", null);
    fixture.insertTimed(C, "000", "ACTIVE", "2026-12-04 00:00:00", null);

    assertThat(bidNos(items(6))).containsExactly(A);
    assertThat(count()).isEqualTo(1);
  }

  @Test
  void 오늘_000과_001이_있는_공고는_한_번만_나오고_행은_001이다() {
    fixture.insertTimed(A, "000", "ACTIVE", "2026-12-03 08:00:00", null);
    fixture.insertTimed(A, "001", "ACTIVE", "2026-12-03 09:00:00", null);

    List<BidNotice> result = items(6);

    assertThat(result).hasSize(1);
    assertThat(result.get(0).getBidOrd()).isEqualTo("001");
    assertThat(count()).isEqualTo(1);
  }

  @Test
  void 첫_차수가_어제이고_오늘_변경된_공고는_나오지_않는다() {
    fixture.insertTimed(A, "000", "ACTIVE", "2026-12-01 09:00:00", null);
    fixture.insertTimed(A, "001", "ACTIVE", "2026-12-03 09:00:00", null);

    assertThat(items(6)).isEmpty();
    assertThat(count()).isZero();
  }

  @Test
  void 첫_차수가_없거나_공고일시가_NULL인_공고는_예외_없이_빠진다() {
    fixture.insertTimed(A, "001", "ACTIVE", "2026-12-03 09:00:00", null);
    fixture.insertTimed(B, "000", "ACTIVE", null, null);

    assertThat(items(6)).isEmpty();
    assertThat(count()).isZero();
  }

  @Test
  void 최신_차수가_CANCELED이면_000이_대신_나오지_않는다() {
    fixture.insertTimed(A, "000", "ACTIVE", "2026-12-03 09:00:00", null);
    fixture.insertTimed(A, "001", "CANCELED", "2026-12-03 09:30:00", null);

    assertThat(items(6)).isEmpty();
    assertThat(count()).isZero();
  }

  @Test
  void 마감이_지금_이후이거나_NULL인_공고만_나온다() {
    fixture.insertTimed(A, "000", "ACTIVE", "2026-12-03 08:00:00", "2026-12-03 09:59:59");
    fixture.insertTimed(B, "000", "ACTIVE", "2026-12-03 08:00:00", "2026-12-03 10:00:00");
    fixture.insertTimed(C, "000", "ACTIVE", "2026-12-03 08:00:00", null);

    assertThat(bidNos(items(6))).containsExactlyInAnyOrder(B, C);
    assertThat(count()).isEqualTo(2);
  }

  @Test
  void 첫_차수_공고일시_내림차순_같으면_공고번호_오름차순으로_나온다() {
    fixture.insertTimed(C, "000", "ACTIVE", "2026-12-03 09:00:00", null);
    fixture.insertTimed(B, "000", "ACTIVE", "2026-12-03 11:00:00", null);
    fixture.insertTimed(A, "000", "ACTIVE", "2026-12-03 11:00:00", null);

    assertThat(bidNos(items(6))).containsExactly(A, B, C);
  }

  @Test
  void 상한보다_많으면_정렬한_앞_건만_나오고_건수는_전체다() {
    for (int i = 1; i <= 8; i++) {
      fixture.insertTimed("R26BK0000010" + i, "000", "ACTIVE", "2026-12-03 0" + i + ":00:00", null);
    }
    fixture.insertTimed("R26BK0000019", "000", "CANCELED", "2026-12-03 09:30:00", null);
    fixture.insertTimed(
        "R26BK0000020", "000", "ACTIVE", "2026-12-03 09:40:00", "2026-12-03 09:00:00");

    List<BidNotice> result = items(6);

    assertThat(bidNos(result))
        .containsExactly(
            "R26BK00000108",
            "R26BK00000107",
            "R26BK00000106",
            "R26BK00000105",
            "R26BK00000104",
            "R26BK00000103");
    assertThat(count()).isEqualTo(8);
  }

  @Test
  void 오늘_공고가_없으면_빈_목록과_건수_0이다() {
    assertThat(items(6)).isEmpty();
    assertThat(count()).isZero();
  }

  @Test
  void 시계가_KST_자정을_넘기면_새_날짜_기준으로_조회한다() {
    Clock clock = Clock.fixed(Instant.parse("2026-12-03T15:30:00Z"), ZoneOffset.UTC);
    TodayBidReader reader = new TodayBidReader(clock, mapper);
    fixture.insertTimed(A, "000", "ACTIVE", "2026-12-04 01:00:00", null);
    fixture.insertTimed(B, "000", "ACTIVE", "2026-12-03 09:00:00", null);
    fixture.insertTimed(C, "000", "ACTIVE", "2026-12-04 00:10:00", "2026-12-04 00:20:00");

    HomeSection section = reader.read(6);

    assertThat(bidNos(section.items())).containsExactly(A);
    assertThat(section.totalCount()).isEqualTo(1);
  }
}
