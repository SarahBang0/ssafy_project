package com.ssafy.bidalarm.match.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.match.domain.ScoredBidNotice;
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

/** FR-MATCH-01.19 관심 키워드·분류로 거르기, 점수에서 예산 빼기 SQL (D-74). */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class RecommendedBidReaderMatchTest {

  private static final Clock KST =
      Clock.fixed(Instant.parse("2026-12-03T01:00:00Z"), ZoneId.of("Asia/Seoul"));

  private static final String NEGO = "낙030005";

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

  private RecommendedBidResult read(CompanyConditions conditions, RecommendedBidSort sort) {
    return new RecommendedBidReader(KST, mapper).read(conditions, sort, 1, 100);
  }

  private CompanyConditions conditions(
      List<String> include,
      List<String> exclude,
      Long budgetMin,
      Long budgetMax,
      List<String> categories,
      boolean negotiationOnly) {
    return new CompanyConditions(
        include, exclude, budgetMin, budgetMax, categories, negotiationOnly);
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

  /** 키워드 「클라우드」·분류 「소프트웨어」·예산 1천만~1억 (넷 다 예산 안). */
  private CompanyConditions keywordCategoryBudget() {
    return conditions(
        List.of("클라우드"), List.of(), 10_000_000L, 100_000_000L, List.of("소프트웨어"), false);
  }

  private void insertFourCases() {
    fixture.insertWithMidAndPrice("A1", "클라우드 구축", "기타", 50_000_000L);
    fixture.insertWithMidAndPrice("A2", "홈페이지 개편", "소프트웨어", 50_000_000L);
    fixture.insertWithMidAndPrice("A3", "클라우드 플랫폼", "소프트웨어", 50_000_000L);
    fixture.insertWithMidAndPrice("A4", "청사 청소", "기타", 50_000_000L);
  }

  // 케이스 1
  @Test
  void 관심키워드나_관심분류가_하나라도_맞은_공고만_나오고_예산은_점수에_없다() {
    insertFourCases();

    RecommendedBidResult result = read(keywordCategoryBudget());

    assertThat(bidNos(result)).containsExactlyInAnyOrder("A1", "A2", "A3");
    assertThat(result.totalCount()).isEqualTo(3);
    assertThat(scoreOf(result, "A1")).isEqualTo(1);
    assertThat(scoreOf(result, "A2")).isEqualTo(1);
    assertThat(scoreOf(result, "A3")).isEqualTo(2);
  }

  // 케이스 2
  @Test
  void 관심키워드만_저장하면_키워드가_맞은_공고만_나온다() {
    fixture.insertWithMidAndPrice("B1", "클라우드 구축", "소프트웨어", null);
    fixture.insertWithMidAndPrice("B2", "홈페이지 개편", "소프트웨어", null);
    fixture.insertWithMidAndPrice("B3", "청사 청소", "기타", null);

    RecommendedBidResult result =
        read(conditions(List.of("클라우드"), List.of(), null, null, List.of(), false));

    assertThat(bidNos(result)).containsExactly("B1");
    assertThat(result.totalCount()).isEqualTo(1);
  }

  // 케이스 3
  @Test
  void 관심분류만_저장하면_분류가_맞은_공고만_나오고_중분류_없는_공고는_빠진다() {
    fixture.insertWithMidAndPrice("C1", "홈페이지 개편", "소프트웨어", null);
    fixture.insertWithMidAndPrice("C2", "클라우드 구축", "기타", null);
    fixture.insertWithMidAndPrice("C3", "클라우드 구축", null, null);

    RecommendedBidResult result =
        read(conditions(List.of(), List.of(), null, null, List.of("소프트웨어"), false));

    assertThat(bidNos(result)).containsExactly("C1");
    assertThat(result.totalCount()).isEqualTo(1);
  }

  // 케이스 4
  @Test
  void 키워드와_분류_없이_예산만_저장하면_예산_안_공고가_모두_나오고_점수는_0이다() {
    fixture.insertWithAmount("D1", "클라우드 구축", 10_000_000L, null);
    fixture.insertWithAmount("D2", "청사 청소", 20_000_000L, null);
    fixture.insertWithAmount("D3", "홈페이지 개편", 900_000_000L, null);

    RecommendedBidResult result =
        read(conditions(List.of(), List.of(), 1_000_000L, 100_000_000L, List.of(), false));

    assertThat(bidNos(result)).containsExactlyInAnyOrder("D1", "D2");
    assertThat(result.totalCount()).isEqualTo(2);
    assertThat(scoreOf(result, "D1")).isEqualTo(0);
    assertThat(scoreOf(result, "D2")).isEqualTo(0);
  }

  // 케이스 5
  @Test
  void 관심키워드가_여러_개면_하나만_맞아도_나오고_공백_키워드는_모든_단어가_있어야_한다() {
    fixture.insert("E1", "000", "ACTIVE", "보안 강화 AI 도입", null);
    fixture.insert("E2", "000", "ACTIVE", "클라우드 구축", null);
    fixture.insert("E3", "000", "ACTIVE", "AI 학습", null);

    RecommendedBidResult result =
        read(conditions(List.of("AI 보안", "클라우드"), List.of(), null, null, List.of(), false));

    assertThat(bidNos(result)).containsExactlyInAnyOrder("E1", "E2");
    assertThat(result.totalCount()).isEqualTo(2);
  }

  // 케이스 6 ① (회귀 보호)
  @Test
  void 키워드가_맞아도_제외키워드가_있으면_나오지_않는다() {
    fixture.insert("F1", "000", "ACTIVE", "클라우드 구축", null);
    fixture.insert("F2", "000", "ACTIVE", "클라우드 외주 개발", null);

    RecommendedBidResult result =
        read(conditions(List.of("클라우드"), List.of("외주"), null, null, List.of(), false));

    assertThat(bidNos(result)).containsExactly("F1");
    assertThat(result.totalCount()).isEqualTo(1);
  }

  // 케이스 6 ② (회귀 보호)
  @Test
  void 키워드가_맞아도_예산_밖이면_나오지_않는다() {
    fixture.insertWithAmount("G1", "클라우드 구축", 50_000_000L, null);
    fixture.insertWithAmount("G2", "클라우드 도입", 500_000_000L, null);

    RecommendedBidResult result =
        read(conditions(List.of("클라우드"), List.of(), null, 100_000_000L, List.of(), false));

    assertThat(bidNos(result)).containsExactly("G1");
    assertThat(result.totalCount()).isEqualTo(1);
  }

  // 케이스 6 ③ (회귀 보호)
  @Test
  void 키워드가_맞아도_협상만인데_협상이_아니면_나오지_않는다() {
    fixture.insert("H1", "000", "ACTIVE", "클라우드 구축", null, NEGO, null);
    fixture.insert("H2", "000", "ACTIVE", "클라우드 도입", null, "낙030002", null);

    RecommendedBidResult result =
        read(conditions(List.of("클라우드"), List.of(), null, null, List.of(), true));

    assertThat(bidNos(result)).containsExactly("H1");
    assertThat(result.totalCount()).isEqualTo(1);
  }

  // 케이스 7
  @Test
  void 점수순_마감순_금액순_모두_같은_공고만_나오고_전체_건수가_같다() {
    insertFourCases();

    for (RecommendedBidSort sort : RecommendedBidSort.values()) {
      RecommendedBidResult result = read(keywordCategoryBudget(), sort);

      assertThat(bidNos(result)).as(sort.name()).containsExactlyInAnyOrder("A1", "A2", "A3");
      assertThat(result.totalCount()).as(sort.name()).isEqualTo(3);
    }
  }
}
