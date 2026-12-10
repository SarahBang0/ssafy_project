package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.TodayFieldCount;
import com.ssafy.bidalarm.bid.service.TodayBidReader;
import com.ssafy.bidalarm.bid.service.TodayField;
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

/** BUG-1348 홈 오늘 올라온 공고의 분야 카드 조회. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class HomeBidMapperTodayFieldTest {

  private static final LocalDateTime TODAY_START = LocalDateTime.of(2026, 12, 3, 0, 0);
  private static final LocalDateTime TOMORROW_START = LocalDateTime.of(2026, 12, 4, 0, 0);
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 10, 0);

  private static final String TODAY_AM = "2026-12-03 08:00:00";
  private static final String YESTERDAY = "2026-12-02 08:00:00";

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

  private void today(String bidNo, String field) {
    fixture.insertTodayField(bidNo, "000", "ACTIVE", TODAY_AM, null, field);
  }

  @Test
  void 오늘_중분류별_건수가_많은_순_같으면_이름순_상위_3개만_나온다() {
    for (int i = 1; i <= 3; i++) {
      today("A0" + i, "A분야");
      today("B0" + i, "B분야");
    }
    today("C01", "C분야");
    today("C02", "C분야");
    today("D01", "D분야");
    // 오늘 건수에 들어가면 안 되는 것들
    for (int i = 1; i <= 4; i++) {
      fixture.insertTodayField("Y0" + i, "000", "ACTIVE", YESTERDAY, null, "A분야");
    }
    fixture.insertTodayField("X01", "000", "ACTIVE", TODAY_AM, "2026-12-03 09:00:00", "A분야");
    fixture.insertTodayField("Z01", "000", "ACTIVE", TODAY_AM, null, "A분야");
    fixture.insertTodayField("Z01", "001", "CANCELED", "2026-12-03 09:00:00", null, "A분야");
    fixture.insertTodayField("N01", "000", "ACTIVE", TODAY_AM, null, null);
    fixture.insertTodayField("E01", "000", "ACTIVE", TODAY_AM, null, "");

    List<TodayFieldCount> fields = mapper.findTodayFieldCounts(TODAY_START, TOMORROW_START, NOW, 3);

    assertThat(fields)
        .containsExactly(
            new TodayFieldCount("A분야", 3),
            new TodayFieldCount("B분야", 3),
            new TodayFieldCount("C분야", 2));
  }

  @Test
  void 분야의_공고는_최신순_5개이고_어제_공고는_없고_변경_공고는_최신_차수_한_줄이다() {
    fixture.insertTodayField("R01", "000", "ACTIVE", "2026-12-03 01:00:00", null, "A분야");
    fixture.insertTodayField("R02", "000", "ACTIVE", "2026-12-03 02:00:00", null, "A분야");
    fixture.insertTodayField("R03", "000", "ACTIVE", "2026-12-03 03:00:00", null, "A분야");
    fixture.insertTodayField("R04", "000", "ACTIVE", "2026-12-03 04:00:00", null, "A분야");
    fixture.insertTodayField("R05", "000", "ACTIVE", "2026-12-03 05:00:00", null, "A분야");
    fixture.insertTodayField("R06", "000", "ACTIVE", "2026-12-03 06:00:00", null, "A분야");
    fixture.insertTodayField("R07", "000", "ACTIVE", "2026-12-03 06:00:00", null, "A분야");
    fixture.insertTodayField("R08", "000", "ACTIVE", YESTERDAY, null, "A분야");
    fixture.insertTodayField("R09", "000", "ACTIVE", "2026-12-03 09:00:00", null, "A분야");
    fixture.insertTodayField("R09", "001", "ACTIVE", "2026-12-03 09:30:00", null, "A분야");
    fixture.insertTodayField("R10", "000", "ACTIVE", "2026-12-03 09:50:00", null, "B분야");

    List<BidNotice> rows = mapper.findTodayByField(TODAY_START, TOMORROW_START, NOW, "A분야", 5);

    assertThat(rows)
        .extracting(BidNotice::getBidNo)
        .containsExactly("R09", "R06", "R07", "R05", "R04");
    assertThat(rows.get(0).getBidOrd()).isEqualTo("001");
    assertThat(rows).extracting(BidNotice::getBidNo).doesNotContain("R08", "R10");
  }

  @Test
  void 오늘_공고가_없으면_분야_목록이_빈_목록이다() {
    fixture.insertTodayField("R01", "000", "ACTIVE", YESTERDAY, null, "A분야");

    assertThat(mapper.findTodayFieldCounts(TODAY_START, TOMORROW_START, NOW, 3)).isEmpty();
  }

  @Test
  void 중분류가_4개_이상이어도_분야_3개와_분야별_공고_5개까지만_나온다() {
    Clock clock = Clock.fixed(Instant.parse("2026-12-03T01:00:00Z"), ZoneOffset.UTC);
    for (int i = 1; i <= 6; i++) {
      today("A0" + i, "A분야");
    }
    for (int i = 1; i <= 3; i++) {
      today("B0" + i, "B분야");
    }
    today("C01", "C분야");
    today("C02", "C분야");
    today("D01", "D분야");

    List<TodayField> fields = new TodayBidReader(clock, mapper).readFields();

    assertThat(fields).extracting(TodayField::name).containsExactly("A분야", "B분야", "C분야");
    assertThat(fields.get(0).items()).hasSize(5);
  }

  @Test
  void 중분류가_빈_문자열이거나_NULL인_공고는_많아도_분야_카드에서_빠진다() {
    for (int i = 1; i <= 3; i++) {
      fixture.insertTodayField("E0" + i, "000", "ACTIVE", TODAY_AM, null, "");
      fixture.insertTodayField("N0" + i, "000", "ACTIVE", TODAY_AM, null, null);
    }
    today("A01", "A분야");

    List<TodayFieldCount> fields = mapper.findTodayFieldCounts(TODAY_START, TOMORROW_START, NOW, 3);

    assertThat(fields).containsExactly(new TodayFieldCount("A분야", 1));
  }
}
