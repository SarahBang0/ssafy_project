package com.ssafy.bidalarm.match.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.match.dto.RecommendedBidResult;
import com.ssafy.bidalarm.match.service.RecommendedBidReader;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;

/** FR-MATCH-01.1 기본 거르기 SQL. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class RecommendedBidReaderTest {

  private static final Instant NOW = Instant.parse("2026-12-03T01:00:00Z");
  private static final Clock KST = Clock.fixed(NOW, ZoneId.of("Asia/Seoul"));
  private static final Clock UTC = Clock.fixed(NOW, ZoneOffset.UTC);

  private static final String NEGO = "낙030005";

  private static final CompanyConditions EMPTY =
      new CompanyConditions(List.of(), List.of(), null, null, List.of(), false);

  @Autowired RecommendedBidMapper mapper;
  @Autowired DataSource dataSource;

  MatchBidFixture fixture;

  @BeforeEach
  void setUp() {
    fixture = new MatchBidFixture(dataSource);
    fixture.clear();
  }

  private RecommendedBidResult read(Clock clock, CompanyConditions conditions, int page, int size) {
    return new RecommendedBidReader(clock, mapper).read(conditions, page, size);
  }

  private RecommendedBidResult read(CompanyConditions conditions) {
    return read(KST, conditions, 1, 100);
  }

  private List<String> bidNos(RecommendedBidResult result) {
    return result.items().stream().map(BidNotice::getBidNo).toList();
  }

  private void insertCloseAtCases() {
    fixture.insert("D1", "000", "ACTIVE", "제목", "2026-12-03 09:59:59");
    fixture.insert("D2", "000", "ACTIVE", "제목", "2026-12-03 10:00:00");
    fixture.insert("D3", "000", "ACTIVE", "제목", null);
  }

  private void insertNegotiationCases() {
    fixture.insert("E1", "000", "ACTIVE", "제목", null, NEGO, null);
    fixture.insert("E2", "000", "ACTIVE", "제목", null, "낙030002", null);
    fixture.insert("E3", "000", "ACTIVE", "제목", null, null, null);
  }

  // 케이스 1
  @Test
  void 최신_차수가_취소면_나오지_않는다() {
    fixture.insert("A", "000", "ACTIVE", "제목", "2026-12-10 10:00:00");
    fixture.insert("A", "001", "CANCELED", "제목", "2026-12-10 10:00:00");

    RecommendedBidResult result = read(EMPTY);

    assertThat(bidNos(result)).doesNotContain("A");
    assertThat(result.totalCount()).isZero();
  }

  // 케이스 2
  @Test
  void 정정된_공고는_최신_차수_한_행만_나온다() {
    fixture.insert("B", "000", "ACTIVE", "클라우드 구축", null);
    fixture.insert("B", "001", "ACTIVE", "클라우드 구축 (정정)", null);

    RecommendedBidResult result = read(EMPTY);

    assertThat(bidNos(result)).containsExactly("B");
    assertThat(result.items().get(0).getBidOrd()).isEqualTo("001");
    assertThat(result.items().get(0).getTitle()).isEqualTo("클라우드 구축 (정정)");
    assertThat(result.totalCount()).isEqualTo(1);
  }

  // 케이스 3
  @Test
  void 최신_차수가_마감_지났으면_이전_차수로_대신_나오지_않는다() {
    fixture.insert("C", "000", "ACTIVE", "제목", "2026-12-04 10:00:00");
    fixture.insert("C", "001", "ACTIVE", "제목", "2026-12-03 09:59:59");

    RecommendedBidResult result = read(EMPTY);

    assertThat(bidNos(result)).doesNotContain("C");
    assertThat(result.totalCount()).isZero();
  }

  // 케이스 4
  @Test
  void 마감_직전_공고는_빠지고_정각과_마감없음은_나온다() {
    insertCloseAtCases();

    RecommendedBidResult result = read(KST, EMPTY, 1, 100);

    assertThat(bidNos(result)).containsExactlyInAnyOrder("D2", "D3");
    assertThat(result.totalCount()).isEqualTo(2);
  }

  // 케이스 5
  @Test
  void UTC_시계로_보아도_마감_판정이_같다() {
    insertCloseAtCases();

    RecommendedBidResult result = read(UTC, EMPTY, 1, 100);

    assertThat(bidNos(result)).containsExactlyInAnyOrder("D2", "D3");
    assertThat(result.totalCount()).isEqualTo(2);
  }

  // 케이스 6
  @Test
  void 협상만_켜면_협상_공고만_나온다() {
    insertNegotiationCases();
    CompanyConditions conditions =
        new CompanyConditions(List.of(), List.of(), null, null, List.of(), true);

    RecommendedBidResult result = read(conditions);

    assertThat(bidNos(result)).containsExactly("E1");
    assertThat(result.totalCount()).isEqualTo(1);
  }

  // 케이스 7
  @Test
  void 협상만_끄면_낙찰방법과_상관없이_모두_나온다() {
    insertNegotiationCases();

    RecommendedBidResult result = read(EMPTY);

    assertThat(bidNos(result)).containsExactlyInAnyOrder("E1", "E2", "E3");
    assertThat(result.totalCount()).isEqualTo(3);
  }

  // 케이스 8
  @Test
  void 관심_키워드와_분류가_맞지_않아도_빠지지_않는다() {
    fixture.insert("F1", "000", "ACTIVE", "클라우드 구축", null, null, "소프트웨어");
    fixture.insert("F2", "000", "ACTIVE", "청사 청소 용역", null, null, null);
    CompanyConditions conditions =
        new CompanyConditions(List.of("클라우드"), List.of(), null, null, List.of("소프트웨어"), false);

    RecommendedBidResult result = read(conditions);

    assertThat(bidNos(result)).containsExactlyInAnyOrder("F1", "F2");
    assertThat(result.totalCount()).isEqualTo(2);
  }

  // 케이스 9
  @Test
  void 쪽_크기가_2이면_목록은_2개이고_전체_건수는_3이다() {
    fixture.insert("G1", "000", "ACTIVE", "제목", null);
    fixture.insert("G2", "000", "ACTIVE", "제목", null);
    fixture.insert("G3", "000", "ACTIVE", "제목", null);

    RecommendedBidResult result = read(KST, EMPTY, 1, 2);

    assertThat(result.items()).hasSize(2);
    assertThat(result.totalCount()).isEqualTo(3);
  }
}
