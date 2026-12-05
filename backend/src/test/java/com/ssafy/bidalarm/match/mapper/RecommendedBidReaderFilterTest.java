package com.ssafy.bidalarm.match.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.match.dto.RecommendedBidResult;
import com.ssafy.bidalarm.match.service.RecommendedBidReader;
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

/** FR-MATCH-01.2 키워드·예산 거르기 SQL. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class RecommendedBidReaderFilterTest {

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

  private CompanyConditions exclude(String... words) {
    return new CompanyConditions(List.of(), List.of(words), null, null, List.of(), false);
  }

  private CompanyConditions budget(Long min, Long max) {
    return new CompanyConditions(List.of(), List.of(), min, max, List.of(), false);
  }

  private List<String> bidNos(RecommendedBidResult result) {
    return result.items().stream().map(BidNotice::getBidNo).toList();
  }

  private void insertAmountCases() {
    fixture.insertWithAmount("P1", "제목", null, null);
    fixture.insertWithAmount("P2", "제목", 0L, 0L);
    fixture.insertWithAmount("P3", "제목", 1L, 1L);
    fixture.insertWithAmount("P4", "제목", null, 1L);
    fixture.insertWithAmount("P5", "제목", 10_000L, null);
  }

  // 케이스 1
  @Test
  void 제외키워드는_제목에만_적용되고_수요기관명은_보지_않는다() {
    fixture.insert("G1", "000", "ACTIVE", "외주 개발 용역", null);
    fixture.insertWithAgency("G2", "시스템 구축", "외주관리센터");
    fixture.insert("G3", "000", "ACTIVE", "클라우드 구축", null);

    RecommendedBidResult result = read(exclude("외주"));

    assertThat(bidNos(result)).containsExactlyInAnyOrder("G2", "G3");
    assertThat(result.totalCount()).isEqualTo(2);
  }

  // 케이스 2
  @Test
  void 제외키워드는_대소문자를_구분하지_않는다() {
    fixture.insert("H1", "000", "ACTIVE", "ict 용역", null);
    fixture.insert("H2", "000", "ACTIVE", "정보 시스템", null);

    RecommendedBidResult result = read(exclude("ICT"));

    assertThat(bidNos(result)).containsExactlyInAnyOrder("H2");
    assertThat(result.totalCount()).isEqualTo(1);
  }

  // 케이스 3
  @Test
  void 제외키워드의_퍼센트와_밑줄은_글자_그대로_비교한다() {
    fixture.insert("I1", "000", "ACTIVE", "할인 10% 적용", null);
    fixture.insert("I2", "000", "ACTIVE", "10개 기관", null);
    fixture.insert("I3", "000", "ACTIVE", "A_B 연동", null);
    fixture.insert("I4", "000", "ACTIVE", "AXB 연동", null);

    RecommendedBidResult result = read(exclude("10%", "A_B"));

    assertThat(bidNos(result)).containsExactlyInAnyOrder("I2", "I4");
    assertThat(result.totalCount()).isEqualTo(2);
  }

  // 케이스 4
  @Test
  void 제외키워드의_느낌표와_역슬래시도_글자_그대로_비교한다() {
    fixture.insert("J1", "000", "ACTIVE", "A!B 연동", null);
    fixture.insert("J2", "000", "ACTIVE", "AB 연동", null);
    fixture.insert("J3", "000", "ACTIVE", "a\\b 연동", null);
    fixture.insert("J4", "000", "ACTIVE", "ab 연동", null);

    RecommendedBidResult result = read(exclude("A!B", "a\\b"));

    assertThat(bidNos(result)).containsExactlyInAnyOrder("J2", "J4");
    assertThat(result.totalCount()).isEqualTo(2);
  }

  // 케이스 5
  @Test
  void 공백이_든_제외키워드는_모든_단어가_들어_있어야_제외된다() {
    fixture.insert("K1", "000", "ACTIVE", "보수 및 유지 관리", null);
    fixture.insert("K2", "000", "ACTIVE", "시스템 유지보수", null);
    fixture.insert("K3", "000", "ACTIVE", "시스템 유지 관리", null);

    RecommendedBidResult result = read(exclude("유지 보수"));

    assertThat(bidNos(result)).containsExactlyInAnyOrder("K3");
    assertThat(result.totalCount()).isEqualTo(1);
  }

  // 케이스 6
  @Test
  void 관심키워드가_맞아도_제외키워드가_있으면_빠진다() {
    fixture.insert("L1", "000", "ACTIVE", "클라우드 외주 개발", null);
    fixture.insert("L2", "000", "ACTIVE", "클라우드 청소 용역", null);
    fixture.insert("L3", "000", "ACTIVE", "클라우드 구축", null);
    CompanyConditions conditions =
        new CompanyConditions(List.of("클라우드"), List.of("외주", "청소"), null, null, List.of(), false);

    RecommendedBidResult result = read(conditions);

    assertThat(bidNos(result)).containsExactlyInAnyOrder("L3");
    assertThat(result.totalCount()).isEqualTo(1);
  }

  private void insertBoundaryCases() {
    fixture.insertWithAmount("M1", "제목", 100_000_000L, null);
    fixture.insertWithAmount("M2", "제목", 99_999_999L, null);
    fixture.insertWithAmount("M3", "제목", 50_000_000L, null);
    fixture.insertWithAmount("M4", "제목", 50_000_001L, null);
  }

  // 케이스 7 ①
  @Test
  void 예산_하한만_있으면_하한_이상만_나온다() {
    insertBoundaryCases();

    RecommendedBidResult result = read(budget(100_000_000L, null));

    assertThat(bidNos(result)).containsExactlyInAnyOrder("M1");
    assertThat(result.totalCount()).isEqualTo(1);
  }

  // 케이스 7 ②
  @Test
  void 예산_상한만_있으면_상한_이하만_나온다() {
    insertBoundaryCases();

    RecommendedBidResult result = read(budget(null, 50_000_000L));

    assertThat(bidNos(result)).containsExactlyInAnyOrder("M3");
    assertThat(result.totalCount()).isEqualTo(1);
  }

  // 케이스 7 ③
  @Test
  void 예산_하한과_상한이_있으면_양_끝_안쪽만_나온다() {
    insertBoundaryCases();

    RecommendedBidResult result = read(budget(50_000_001L, 99_999_999L));

    assertThat(bidNos(result)).containsExactlyInAnyOrder("M2", "M4");
    assertThat(result.totalCount()).isEqualTo(2);
  }

  // 케이스 8
  @Test
  void 추정가격이_1이하면_배정예산을_표시금액으로_본다() {
    fixture.insertWithAmount("N1", "제목", 1L, 30_000_000L);
    fixture.insertWithAmount("N2", "제목", 0L, 30_000_000L);
    fixture.insertWithAmount("N3", "제목", null, 30_000_000L);
    fixture.insertWithAmount("N4", "제목", 50_000_000L, 30_000_000L);

    RecommendedBidResult result = read(budget(30_000_000L, 30_000_000L));

    assertThat(bidNos(result)).containsExactlyInAnyOrder("N1", "N2", "N3");
    assertThat(result.totalCount()).isEqualTo(3);
  }

  // 케이스 9
  @Test
  void 예산을_걸면_금액_없는_공고는_빠진다() {
    insertAmountCases();

    RecommendedBidResult result = read(budget(0L, null));

    assertThat(bidNos(result)).containsExactlyInAnyOrder("P5");
    assertThat(result.totalCount()).isEqualTo(1);
  }

  // 케이스 10 (회귀 보호)
  @Test
  void 예산을_안_걸면_금액_없는_공고도_나온다() {
    insertAmountCases();

    RecommendedBidResult result = read(budget(null, null));

    assertThat(bidNos(result)).containsExactlyInAnyOrder("P1", "P2", "P3", "P4", "P5");
    assertThat(result.totalCount()).isEqualTo(5);
  }
}
