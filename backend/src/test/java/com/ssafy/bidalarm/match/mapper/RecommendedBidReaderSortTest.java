package com.ssafy.bidalarm.match.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.match.dto.RecommendedBidResult;
import com.ssafy.bidalarm.match.service.RecommendedBidReader;
import com.ssafy.bidalarm.match.service.RecommendedBidSort;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;

/** FR-MATCH-01.9 맞춤 공고 sort 3가지 SQL. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class RecommendedBidReaderSortTest {

  private static final Clock KST =
      Clock.fixed(Instant.parse("2026-12-03T01:00:00Z"), ZoneId.of("Asia/Seoul"));

  @Autowired RecommendedBidMapper mapper;
  @Autowired DataSource dataSource;

  MatchBidFixture fixture;

  @BeforeEach
  void setUp() {
    fixture = new MatchBidFixture(dataSource);
    fixture.clear();
  }

  private RecommendedBidResult read(
      CompanyConditions conditions, RecommendedBidSort sort, int page, int size) {
    return new RecommendedBidReader(KST, mapper).read(conditions, sort, page, size);
  }

  private CompanyConditions include(String... words) {
    return new CompanyConditions(List.of(words), List.of(), null, null, List.of(), false);
  }

  private CompanyConditions empty() {
    return new CompanyConditions(List.of(), List.of(), null, null, List.of(), false);
  }

  private List<String> bidNos(RecommendedBidResult result) {
    return result.items().stream().map(BidNotice::getBidNo).toList();
  }

  // 케이스 1 (회귀 보호)
  @Test
  void SCORE는_01_3과_같이_동점이면_첫_차수_게시일_최신순_공고번호순이다() {
    fixture.insertNoticed("X1", "000", "제목", "2026-12-01 09:00:00");
    fixture.insertNoticed("X2", "000", "제목", "2026-12-02 09:00:00");
    fixture.insertNoticed("X3", "000", "제목", null);
    fixture.insertNoticed("X4", "000", "제목", "2026-12-02 09:00:00");
    fixture.insertNoticed("X5", "000", "제목", "2026-11-30 09:00:00");
    fixture.insertNoticed("X5", "001", "제목", "2026-12-02 09:00:00");

    RecommendedBidResult result = read(empty(), RecommendedBidSort.SCORE, 1, 100);

    assertThat(bidNos(result)).containsExactly("X2", "X4", "X1", "X5", "X3");
  }

  // 케이스 2
  @Test
  void CLOSE_AT은_마감이_빠른순이고_같으면_점수_공고번호순이며_마감_없음은_뒤다() {
    fixture.insert("C7", "000", "ACTIVE", "AI 제목", "2026-12-03 10:00:00");
    fixture.insert("C2", "000", "ACTIVE", "AI 제목", "2026-12-04 10:00:00");
    fixture.insert("C5", "000", "ACTIVE", "AI 구축", "2026-12-05 18:00:00");
    fixture.insert("C3", "000", "ACTIVE", "AI 구축", "2026-12-05 18:00:00");
    fixture.insert("C4", "000", "ACTIVE", "AI 제목", "2026-12-05 18:00:00");
    fixture.insert("C1", "000", "ACTIVE", "AI 구축", null);
    fixture.insert("C6", "000", "ACTIVE", "AI 제목", null);

    RecommendedBidResult result = read(include("AI", "구축"), RecommendedBidSort.CLOSE_AT, 1, 100);

    assertThat(bidNos(result)).containsExactly("C7", "C2", "C3", "C5", "C4", "C1", "C6");
  }

  // 케이스 3
  @Test
  void CLOSE_AT은_여러_차수_공고를_최신_차수_마감으로_비교하고_한_건만_나온다() {
    fixture.insert("D1", "000", "ACTIVE", "제목", "2026-12-04 10:00:00");
    fixture.insert("D1", "001", "ACTIVE", "제목", "2026-12-10 10:00:00");
    fixture.insert("D2", "000", "ACTIVE", "제목", "2026-12-06 10:00:00");

    RecommendedBidResult result = read(empty(), RecommendedBidSort.CLOSE_AT, 1, 100);

    assertThat(bidNos(result)).containsExactly("D2", "D1");
  }

  // 케이스 4
  @Test
  void PRICE는_표시_금액_큰순이고_같으면_점수_공고번호순이며_금액_없음은_뒤다() {
    fixture.insertWithAmount("P2", "AI 제목", 0L, 300_000_000L);
    fixture.insertWithAmount("P5", "AI 제목", 200_000_000L, 900_000_000L);
    fixture.insertWithAmount("P4", "AI 구축", 100_000_000L, null);
    fixture.insertWithAmount("P7", "AI 구축", 100_000_000L, null);
    fixture.insertWithAmount("P1", "AI 제목", 100_000_000L, null);
    fixture.insertWithAmount("P3", "AI 구축", 1L, 1L);
    fixture.insertWithAmount("P6", "AI 제목", null, null);

    RecommendedBidResult result = read(include("AI", "구축"), RecommendedBidSort.PRICE, 1, 100);

    assertThat(bidNos(result)).containsExactly("P2", "P5", "P4", "P7", "P1", "P3", "P6");
  }

  // 케이스 5 (회귀 보호)
  @Test
  void 거르기와_전체_건수는_sort와_관계없이_같다() {
    fixture.insertWithStatusCloseAndAmount(
        "F1", "ACTIVE", "AI 구축", "2026-12-10 10:00:00", null, 200_000_000L);
    fixture.insertWithStatusCloseAndAmount(
        "F2", "ACTIVE", "AI 청소", "2026-12-10 10:00:00", null, 200_000_000L);
    fixture.insertWithStatusCloseAndAmount(
        "F3", "ACTIVE", "AI 구축", "2026-12-02 10:00:00", null, 200_000_000L);
    fixture.insertWithStatusCloseAndAmount(
        "F4", "CANCELED", "AI 구축", "2026-12-10 10:00:00", null, 200_000_000L);
    fixture.insertWithStatusCloseAndAmount(
        "F5", "ACTIVE", "AI 구축", "2026-12-10 10:00:00", null, 900_000_000L);
    fixture.insertWithStatusCloseAndAmount(
        "F6", "ACTIVE", "AI 구축", "2026-12-11 10:00:00", null, 300_000_000L);
    CompanyConditions conditions =
        new CompanyConditions(
            List.of("AI"), List.of("청소"), 100_000_000L, 500_000_000L, List.of(), false);

    for (RecommendedBidSort sort : RecommendedBidSort.values()) {
      RecommendedBidResult result = read(conditions, sort, 1, 100);

      assertThat(bidNos(result)).as(sort.name()).containsExactlyInAnyOrder("F1", "F6");
      assertThat(result.totalCount()).as(sort.name()).isEqualTo(2);
    }
  }

  // 케이스 6
  @Test
  void CLOSE_AT으로_size_10씩_이어_붙이면_중복_누락_없이_전체_순서와_같다() {
    for (int i = 1; i <= 20; i++) {
      fixture.insert(
          String.format("B%02d", i),
          "000",
          "ACTIVE",
          "제목",
          String.format("2026-12-%02d 10:00:00", 31 - i));
    }
    for (int i = 21; i <= 23; i++) {
      fixture.insert(String.format("B%02d", i), "000", "ACTIVE", "제목", "2026-12-05 10:00:00");
    }
    fixture.insert("B24", "000", "ACTIVE", "제목", null);
    fixture.insert("B25", "000", "ACTIVE", "제목", null);

    RecommendedBidResult page1 = read(empty(), RecommendedBidSort.CLOSE_AT, 1, 10);
    RecommendedBidResult page2 = read(empty(), RecommendedBidSort.CLOSE_AT, 2, 10);
    RecommendedBidResult page3 = read(empty(), RecommendedBidSort.CLOSE_AT, 3, 10);

    assertThat(page1.items()).hasSize(10);
    assertThat(page2.items()).hasSize(10);
    assertThat(page3.items()).hasSize(5);
    assertThat(page1.totalCount()).isEqualTo(25);
    assertThat(page2.totalCount()).isEqualTo(25);
    assertThat(page3.totalCount()).isEqualTo(25);
    List<String> joined = new ArrayList<>();
    joined.addAll(bidNos(page1));
    joined.addAll(bidNos(page2));
    joined.addAll(bidNos(page3));
    List<String> expected = new ArrayList<>(List.of("B21", "B22", "B23"));
    for (int i = 20; i >= 1; i--) {
      expected.add(String.format("B%02d", i));
    }
    expected.add("B24");
    expected.add("B25");
    assertThat(joined).containsExactly(expected.toArray(new String[0]));
  }
}
