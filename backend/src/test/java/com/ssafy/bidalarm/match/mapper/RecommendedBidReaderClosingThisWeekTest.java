package com.ssafy.bidalarm.match.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.match.dto.RecommendedBidResult;
import com.ssafy.bidalarm.match.service.RecommendedBidReader;
import com.ssafy.bidalarm.match.service.RecommendedBidSort;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;

/** FR-BID-01.23 맞춤 공고의 「이번 주 마감」 수 SQL. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class RecommendedBidReaderClosingThisWeekTest {

  private static final ZoneId KST_ZONE = ZoneId.of("Asia/Seoul");

  @Autowired RecommendedBidMapper mapper;
  @Autowired DataSource dataSource;

  MatchBidFixture fixture;

  @BeforeEach
  void setUp() {
    fixture = new MatchBidFixture(dataSource);
    fixture.clear();
  }

  private static CompanyConditions all() {
    return new CompanyConditions(List.of(), List.of(), null, null, List.of(), false);
  }

  private RecommendedBidResult read(
      String nowKst, CompanyConditions conditions, RecommendedBidSort sort, int page) {
    Clock clock = Clock.fixed(Instant.parse(nowKst), KST_ZONE);
    return new RecommendedBidReader(clock, mapper).read(conditions, sort, page, 100);
  }

  private RecommendedBidResult read(String nowKst) {
    return read(nowKst, all(), RecommendedBidSort.SCORE, 1);
  }

  // 케이스 1
  @Test
  void 지금부터_다음_월요일_0시_전까지_마감하는_공고만_센다() {
    fixture.insert("A1", "000", "ACTIVE", "제목", "2026-12-09 10:00:00");
    fixture.insert("A2", "000", "ACTIVE", "제목", "2026-12-13 23:59:59");
    fixture.insert("A3", "000", "ACTIVE", "제목", "2026-12-14 00:00:00");
    fixture.insert("A4", "000", "ACTIVE", "제목", null);

    RecommendedBidResult result = read("2026-12-09T01:00:00Z");

    assertThat(result.closingThisWeekCount()).isEqualTo(2);
    assertThat(result.totalCount()).isEqualTo(4);
  }

  // 케이스 2
  @Test
  void 월요일이면_다음_월요일_0시_전까지가_이번_주다() {
    fixture.insert("B1", "000", "ACTIVE", "제목", "2026-12-20 23:59:59");
    fixture.insert("B2", "000", "ACTIVE", "제목", "2026-12-21 00:00:00");

    RecommendedBidResult result = read("2026-12-14T01:00:00Z");

    assertThat(result.closingThisWeekCount()).isEqualTo(1);
  }

  // 케이스 3
  @Test
  void 일요일이면_그날_남은_시간에_마감하는_공고만_센다() {
    fixture.insert("C1", "000", "ACTIVE", "제목", "2026-12-13 23:00:00");
    fixture.insert("C2", "000", "ACTIVE", "제목", "2026-12-14 09:00:00");

    RecommendedBidResult result = read("2026-12-13T11:00:00Z");

    assertThat(result.closingThisWeekCount()).isEqualTo(1);
  }

  // 케이스 4
  @Test
  void 정정공고가_있으면_최신_차수의_마감일로_센다() {
    fixture.insert("D1", "000", "ACTIVE", "제목", "2026-12-12 10:00:00");
    fixture.insert("D1", "001", "ACTIVE", "제목", "2026-12-16 10:00:00");

    RecommendedBidResult result = read("2026-12-09T01:00:00Z");

    assertThat(result.closingThisWeekCount()).isZero();
  }

  // 케이스 5
  @Test
  void 제외키워드에_걸리는_공고는_이번_주_마감에서도_뺀다() {
    fixture.insert("E1", "000", "ACTIVE", "외주 용역", "2026-12-10 10:00:00");
    fixture.insert("E2", "000", "ACTIVE", "시스템 구축", "2026-12-10 10:00:00");
    CompanyConditions exclude =
        new CompanyConditions(List.of(), List.of("외주"), null, null, List.of(), false);

    RecommendedBidResult result =
        read("2026-12-09T01:00:00Z", exclude, RecommendedBidSort.SCORE, 1);

    assertThat(result.closingThisWeekCount()).isEqualTo(1);
  }

  // 케이스 6
  @Test
  void 쪽과_정렬이_달라져도_이번_주_마감_수는_같다() {
    fixture.insert("F1", "000", "ACTIVE", "제목", "2026-12-10 10:00:00");
    fixture.insert("F2", "000", "ACTIVE", "제목", "2026-12-11 10:00:00");
    fixture.insert("F3", "000", "ACTIVE", "제목", "2026-12-12 10:00:00");

    RecommendedBidResult emptyPage =
        read("2026-12-09T01:00:00Z", all(), RecommendedBidSort.SCORE, 99);
    RecommendedBidResult otherSort =
        read("2026-12-09T01:00:00Z", all(), RecommendedBidSort.CLOSE_AT, 1);

    assertThat(emptyPage.items()).isEmpty();
    assertThat(emptyPage.closingThisWeekCount()).isEqualTo(3);
    assertThat(otherSort.closingThisWeekCount()).isEqualTo(3);
  }

  // 케이스 7
  @Test
  void 시계가_UTC여도_한국_시각_기준으로_이번_주를_센다() {
    fixture.insert("G1", "000", "ACTIVE", "제목", "2026-12-20 23:59:59");
    fixture.insert("G2", "000", "ACTIVE", "제목", "2026-12-21 00:00:00");
    Clock utcClock = Clock.fixed(Instant.parse("2026-12-13T15:00:00Z"), ZoneId.of("UTC"));

    RecommendedBidResult result =
        new RecommendedBidReader(utcClock, mapper).read(all(), RecommendedBidSort.SCORE, 1, 100);

    assertThat(result.closingThisWeekCount()).isEqualTo(1);
  }
}
