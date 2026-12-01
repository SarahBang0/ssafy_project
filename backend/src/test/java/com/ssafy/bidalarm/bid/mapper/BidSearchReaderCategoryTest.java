package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.dto.BidSummary;
import com.ssafy.bidalarm.bid.service.BidSearchCondition;
import com.ssafy.bidalarm.bid.service.BidSearchReader;
import com.ssafy.bidalarm.bid.service.BidSearchResult;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-BID-02.5 분류·협상 조건과 조건 조합. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BidSearchReaderCategoryTest {

  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-12-03T01:00:00Z"), ZoneOffset.UTC);

  private static final String SW = "SW 및 시스템 개발";
  private static final String BUILD = "건설";
  private static final String NEGO = BidSummary.NEGOTIATION_CODE;
  private static final String GENERAL = "낙030002";

  private static final String A = "R26BK00000001";
  private static final String B = "R26BK00000002";
  private static final String C = "R26BK00000003";
  private static final String D = "R26BK00000004";
  private static final String E = "R26BK00000005";
  private static final String F = "R26BK00000006";
  private static final String G = "R26BK00000007";
  private static final String H = "R26BK00000008";

  @Autowired BidSearchMapper mapper;
  @Autowired DataSource dataSource;

  BidNoticeFixture fixture;

  @BeforeEach
  void setUp() {
    JdbcTemplate jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    fixture = new BidNoticeFixture(dataSource);
  }

  private BidSearchResult read(BidSearchCondition c) {
    return new BidSearchReader(CLOCK, mapper).read(c);
  }

  private BidSearchResult readCategory(String category) {
    BidSearchCondition c = new BidSearchCondition();
    c.setCategory(category);
    return read(c);
  }

  private BidSearchResult readNegotiation(Boolean negotiation) {
    BidSearchCondition c = new BidSearchCondition();
    c.setNegotiation(negotiation);
    return read(c);
  }

  private void assertFound(BidSearchResult result, String... expected) {
    List<String> nos = bidNos(result.items());
    assertThat(nos).containsExactlyInAnyOrder(expected);
    assertThat(result.totalCount()).isEqualTo(nos.size());
  }

  private List<String> bidNos(List<BidNotice> list) {
    return list.stream().map(BidNotice::getBidNo).toList();
  }

  private void insertCategory(String bidNo, String lrg, String mid, String name) {
    fixture.insertClassified(
        bidNo, "000", "공고 " + bidNo, null, null, null, null, lrg, mid, name, null);
  }

  private void insertAward(String bidNo, String awardMethodCode) {
    fixture.insertClassified(
        bidNo, "000", "공고 " + bidNo, null, null, null, null, null, null, null, awardMethodCode);
  }

  @Test
  @DisplayName("1. 분류는 중분류 이름이 같은 공고만 찾고 대분류·세부분류에만 있는 이름은 안 걸린다")
  void 분류는_중분류만_비교한다() {
    insertCategory(A, null, SW, null);
    insertCategory(B, SW, null, null);
    insertCategory(C, null, null, SW);
    insertCategory(D, null, BUILD, null);

    assertFound(readCategory(SW), A);
  }

  @Test
  @DisplayName("2. 분류는 대소문자를 무시한다")
  void 분류_대소문자를_무시한다() {
    insertCategory(A, null, SW, null);
    insertCategory(B, null, BUILD, null);

    assertFound(readCategory("sw 및 시스템 개발"), A);
  }

  @Test
  @DisplayName("3-1. 분류 앞뒤 공백은 지우고 찾는다")
  void 분류_앞뒤_공백은_지운다() {
    insertCategory(A, null, SW, null);
    insertCategory(B, null, BUILD, null);

    assertFound(readCategory("  SW 및 시스템 개발\t"), A);
  }

  @Test
  @DisplayName("3-2. 분류의 일부만 쓰면 안 걸린다")
  void 분류_일부만으로는_안_걸린다() {
    insertCategory(A, null, SW, null);
    insertCategory(B, null, BUILD, null);

    assertFound(readCategory("SW"));
  }

  @ParameterizedTest(name = "4. 분류 [{0}] 은 조건 없음이다")
  @NullAndEmptySource
  @ValueSource(strings = {"　\t"})
  void 분류가_비어_있으면_조건_없음이다(String category) {
    insertCategory(A, null, SW, null);
    insertCategory(B, null, BUILD, null);
    insertCategory(C, null, "물품", null);

    assertFound(readCategory(category), A, B, C);
  }

  @Test
  @DisplayName("5. 중분류가 NULL인 공고는 분류 조건에 안 걸린다")
  void 중분류가_NULL이면_분류_조건에서_빠진다() {
    insertCategory(A, null, null, null);
    insertCategory(B, null, SW, null);

    assertFound(readCategory(SW), B);
  }

  @Test
  @DisplayName("6. 협상만 보기는 낙찰방법 코드가 낙030005인 공고만 찾는다")
  void 협상만_보기는_협상_코드만_찾는다() {
    insertAward(A, NEGO);
    insertAward(B, GENERAL);
    insertAward(C, null);

    assertFound(readNegotiation(true), A);
  }

  @ParameterizedTest(name = "7. negotiation={0} 은 조건 없음이다")
  @NullSource
  @ValueSource(booleans = {false})
  void 협상이_false나_null이면_조건_없음이다(Boolean negotiation) {
    insertAward(A, NEGO);
    insertAward(B, GENERAL);
    insertAward(C, null);

    assertFound(readNegotiation(negotiation), A, B, C);
  }

  @Test
  @DisplayName("8-1. 분류는 최신 차수 값으로 비교한다")
  void 분류는_최신_차수_값으로_비교한다() {
    fixture.insertClassified("P", "000", "공고 P", null, null, null, null, null, "X", null, NEGO);
    fixture.insertClassified("P", "001", "공고 P", null, null, null, null, null, "Y", null, GENERAL);
    fixture.insertClassified("Q", "000", "공고 Q", null, null, null, null, null, "X", null, NEGO);

    assertFound(readCategory("X"), "Q");
  }

  @Test
  @DisplayName("8-2. 협상은 최신 차수 값으로 비교한다")
  void 협상은_최신_차수_값으로_비교한다() {
    fixture.insertClassified("P", "000", "공고 P", null, null, null, null, null, "X", null, NEGO);
    fixture.insertClassified("P", "001", "공고 P", null, null, null, null, null, "Y", null, GENERAL);
    fixture.insertClassified("Q", "000", "공고 Q", null, null, null, null, null, "X", null, NEGO);

    assertFound(readNegotiation(true), "Q");
  }

  private BidSearchCondition allConditions() {
    BidSearchCondition c = new BidSearchCondition();
    c.setKeyword("시스템");
    c.setAgency("서울");
    c.setMinPrice(100_000_000L);
    c.setMaxPrice(200_000_000L);
    c.setCloseFrom(LocalDate.of(2026, 12, 1));
    c.setCloseTo(LocalDate.of(2026, 12, 20));
    c.setCategory(SW);
    c.setNegotiation(true);
    c.setIncludeClosed(false);
    return c;
  }

  /** 만족 공고 1건(A)과, 조건 하나씩만 어긋난 7건(B~H)을 넣는다. */
  private void insertCombination(boolean withSatisfying) {
    String ok = "2026-12-10 10:00:00";
    if (withSatisfying) {
      fixture.insertClassified(
          A, "000", "스마트 시스템 구축", "서울특별시", 150_000_000L, null, ok, null, SW, null, NEGO);
    }
    fixture.insertClassified(
        B, "000", "청소 용역", "서울특별시", 150_000_000L, null, ok, null, SW, null, NEGO);
    fixture.insertClassified(
        C, "000", "스마트 시스템 구축", "부산광역시", 150_000_000L, null, ok, null, SW, null, NEGO);
    fixture.insertClassified(
        D, "000", "스마트 시스템 구축", "서울특별시", 300_000_000L, null, ok, null, SW, null, NEGO);
    fixture.insertClassified(
        E,
        "000",
        "스마트 시스템 구축",
        "서울특별시",
        150_000_000L,
        null,
        "2026-12-25 10:00:00",
        null,
        SW,
        null,
        NEGO);
    fixture.insertClassified(
        F, "000", "스마트 시스템 구축", "서울특별시", 150_000_000L, null, ok, null, BUILD, null, NEGO);
    fixture.insertClassified(
        G, "000", "스마트 시스템 구축", "서울특별시", 150_000_000L, null, ok, null, SW, null, GENERAL);
    fixture.insertClassified(
        H,
        "000",
        "스마트 시스템 구축",
        "서울특별시",
        150_000_000L,
        null,
        "2026-12-02 10:00:00",
        null,
        SW,
        null,
        NEGO);
  }

  @Test
  @DisplayName("9. 모든 조건을 만족하는 공고만 남고 하나라도 어긋나면 빠진다")
  void 모든_조건을_만족하는_공고만_남는다() {
    insertCombination(true);

    assertFound(read(allConditions()), A);
  }

  @Test
  @DisplayName("10. 조건 하나씩만 어긋난 공고뿐이면 빈 목록이다")
  void 어긋난_공고뿐이면_빈_목록이다() {
    insertCombination(false);

    assertFound(read(allConditions()));
  }
}
