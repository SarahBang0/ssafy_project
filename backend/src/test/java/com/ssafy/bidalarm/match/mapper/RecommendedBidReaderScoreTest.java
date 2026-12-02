package com.ssafy.bidalarm.match.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.match.domain.ScoredBidNotice;
import com.ssafy.bidalarm.match.dto.RecommendedBidResult;
import com.ssafy.bidalarm.match.service.RecommendedBidReader;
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

/** FR-MATCH-01.3 공고 점수·정렬·페이지 SQL. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class RecommendedBidReaderScoreTest {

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

  private RecommendedBidResult read(CompanyConditions conditions) {
    return new RecommendedBidReader(KST, mapper).read(conditions, 1, 100);
  }

  private CompanyConditions include(String... words) {
    return new CompanyConditions(List.of(words), List.of(), null, null, List.of(), false);
  }

  private CompanyConditions categories(String... names) {
    return new CompanyConditions(List.of(), List.of(), null, null, List.of(names), false);
  }

  private CompanyConditions empty() {
    return new CompanyConditions(List.of(), List.of(), null, null, List.of(), false);
  }

  private List<String> bidNos(RecommendedBidResult result) {
    return result.items().stream().map(BidNotice::getBidNo).toList();
  }

  private int scoreOf(RecommendedBidResult result, String bidNo) {
    return result.items().stream()
        .filter(i -> i.getBidNo().equals(bidNo))
        .findFirst()
        .map(ScoredBidNotice::getScore)
        .orElseThrow();
  }

  // 케이스 1
  @Test
  void 관심키워드_일치_개수만큼_점수가_붙고_점수순으로_정렬된다() {
    fixture.insertNoticed("Q1", "000", "AI 클라우드 구축", "2026-11-01 09:00:00");
    fixture.insertNoticed("Q2", "000", "AI 학습", "2026-11-15 09:00:00");
    fixture.insertNoticed("Q3", "000", "홈페이지 개편", "2026-12-01 09:00:00");

    RecommendedBidResult result = read(include("AI", "클라우드"));

    assertThat(scoreOf(result, "Q1")).isEqualTo(2);
    assertThat(scoreOf(result, "Q2")).isEqualTo(1);
    assertThat(scoreOf(result, "Q3")).isEqualTo(0);
    assertThat(bidNos(result)).containsExactly("Q1", "Q2", "Q3");
  }

  // 케이스 2
  @Test
  void 관심키워드는_대소문자를_구분하지_않고_제목에_여러_번_나와도_1점이다() {
    fixture.insert("R1", "000", "ACTIVE", "AI ai 분석", null);

    RecommendedBidResult result = read(include("AI"));

    assertThat(scoreOf(result, "R1")).isEqualTo(1);
  }

  // 케이스 3
  @Test
  void 공백으로_나뉜_관심키워드는_모든_단어가_제목에_있어야_점수가_붙는다() {
    fixture.insert("S1", "000", "ACTIVE", "보안 강화 AI 도입", null);
    fixture.insert("S2", "000", "ACTIVE", "AI 학습", null);

    RecommendedBidResult result = read(include("AI 보안"));

    assertThat(scoreOf(result, "S1")).isEqualTo(1);
    assertThat(scoreOf(result, "S2")).isEqualTo(0);
  }

  // 케이스 4
  @Test
  void 관심키워드의_퍼센트는_글자_그대로_비교한다() {
    fixture.insert("T1", "000", "ACTIVE", "할인 10% 적용", null);
    fixture.insert("T2", "000", "ACTIVE", "10개 기관", null);

    RecommendedBidResult result = read(include("10%"));

    assertThat(scoreOf(result, "T1")).isEqualTo(1);
    assertThat(scoreOf(result, "T2")).isEqualTo(0);
  }

  // 케이스 5
  @Test
  void 관심분류는_중분류와_대소문자_무시로_정확히_같을_때만_점수가_붙는다() {
    fixture.insertWithCategory("U1", "제목", null, "소프트웨어");
    fixture.insertWithCategory("U2", "제목", null, "소프트웨어개발");
    fixture.insertWithCategory("U3", "제목", "소프트웨어", "기타");
    fixture.insertWithCategory("U4", "제목", null, null);
    fixture.insertWithCategory("U5", "제목", null, "IT서비스");

    RecommendedBidResult result = read(categories("소프트웨어", "it서비스"));

    assertThat(scoreOf(result, "U1")).isEqualTo(1);
    assertThat(scoreOf(result, "U2")).isEqualTo(0);
    assertThat(scoreOf(result, "U3")).isEqualTo(0);
    assertThat(scoreOf(result, "U4")).isEqualTo(0);
    assertThat(scoreOf(result, "U5")).isEqualTo(1);
  }

  // 케이스 6 ①
  @Test
  void 예산_조건이_있으면_거르기를_통과한_모든_공고가_1점을_받는다() {
    fixture.insertWithAmount("V1", "AI 구축", 10_000_000L, null);
    fixture.insertWithAmount("V2", "홈페이지 개편", 20_000_000L, null);
    CompanyConditions conditions =
        new CompanyConditions(List.of(), List.of(), 0L, null, List.of(), false);

    RecommendedBidResult result = read(conditions);

    assertThat(scoreOf(result, "V1")).isEqualTo(1);
    assertThat(scoreOf(result, "V2")).isEqualTo(1);
  }

  // 케이스 6 ②
  @Test
  void 예산_조건이_없으면_관심키워드_점수만_붙는다() {
    fixture.insertWithAmount("V1", "AI 구축", 10_000_000L, null);
    fixture.insertWithAmount("V2", "홈페이지 개편", 20_000_000L, null);

    RecommendedBidResult result = read(include("AI"));

    assertThat(scoreOf(result, "V1")).isEqualTo(1);
    assertThat(scoreOf(result, "V2")).isEqualTo(0);
  }

  // 케이스 7
  @Test
  void 키워드_분류_예산_점수는_합산된다() {
    fixture.insertWithMidAndPrice("W1", "AI 구축", "소프트웨어", 10_000_000L);
    CompanyConditions conditions =
        new CompanyConditions(List.of("AI"), List.of(), 0L, null, List.of("소프트웨어"), false);

    RecommendedBidResult result = read(conditions);

    assertThat(scoreOf(result, "W1")).isEqualTo(3);
  }

  // 케이스 8
  @Test
  void 동점이면_첫_차수_게시일_최신순_같으면_공고번호순_게시일_없으면_맨_뒤다() {
    fixture.insertNoticed("X1", "000", "제목", "2026-12-01 09:00:00");
    fixture.insertNoticed("X2", "000", "제목", "2026-12-02 09:00:00");
    fixture.insertNoticed("X3", "000", "제목", null);
    fixture.insertNoticed("X4", "000", "제목", "2026-12-02 09:00:00");
    fixture.insertNoticed("X5", "000", "제목", "2026-11-30 09:00:00");
    fixture.insertNoticed("X5", "001", "제목", "2026-12-02 09:00:00");

    RecommendedBidResult result = read(empty());

    assertThat(bidNos(result)).containsExactly("X2", "X4", "X1", "X5", "X3");
  }

  // 케이스 9
  @Test
  void 쪽마다_size건씩_자르고_전체_건수는_그대로이며_이어_붙이면_중복_누락이_없다() {
    for (int i = 1; i <= 25; i++) {
      fixture.insertNoticed(
          String.format("B%02d", i), "000", "제목", String.format("2026-11-%02d 09:00:00", i));
    }
    RecommendedBidReader reader = new RecommendedBidReader(KST, mapper);

    RecommendedBidResult page1 = reader.read(empty(), 1, 10);
    RecommendedBidResult page2 = reader.read(empty(), 2, 10);
    RecommendedBidResult page3 = reader.read(empty(), 3, 10);
    RecommendedBidResult page4 = reader.read(empty(), 4, 10);

    assertThat(page1.items()).hasSize(10);
    assertThat(page2.items()).hasSize(10);
    assertThat(page3.items()).hasSize(5);
    assertThat(page4.items()).isEmpty();
    assertThat(page1.totalCount()).isEqualTo(25);
    assertThat(page2.totalCount()).isEqualTo(25);
    assertThat(page3.totalCount()).isEqualTo(25);
    assertThat(page4.totalCount()).isEqualTo(25);
    List<String> joined = new ArrayList<>();
    joined.addAll(bidNos(page1));
    joined.addAll(bidNos(page2));
    joined.addAll(bidNos(page3));
    List<String> expected = new ArrayList<>();
    for (int i = 25; i >= 1; i--) {
      expected.add(String.format("B%02d", i));
    }
    assertThat(joined).containsExactly(expected.toArray(new String[0]));
  }

  // 케이스 10 (회귀 보호)
  @Test
  void 점수가_0점인_공고도_목록과_전체_건수에_포함된다() {
    fixture.insert("Z1", "000", "ACTIVE", "AI 학습", null);
    fixture.insert("Z2", "000", "ACTIVE", "홈페이지", null);
    fixture.insert("Z3", "000", "ACTIVE", "청소 용역", null);

    RecommendedBidResult result = read(include("AI"));

    assertThat(result.totalCount()).isEqualTo(3);
    assertThat(result.items()).hasSize(3);
  }
}
