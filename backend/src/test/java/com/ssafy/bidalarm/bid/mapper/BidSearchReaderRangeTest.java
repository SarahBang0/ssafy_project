package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidNotice;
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
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-BID-02.4 범위 조건(예산·마감일). */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BidSearchReaderRangeTest {

  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-12-03T01:00:00Z"), ZoneOffset.UTC);

  private static final String A = "R26BK00000001";
  private static final String B = "R26BK00000002";
  private static final String C = "R26BK00000003";
  private static final String D = "R26BK00000004";
  private static final String E = "R26BK00000005";
  private static final String F = "R26BK00000006";

  private static final String NOTICED = "2026-11-20 09:00:00";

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

  private BidSearchResult read(BidSearchCondition condition) {
    return new BidSearchReader(CLOCK, mapper).read(condition);
  }

  private List<String> bidNos(BidSearchResult result) {
    return result.items().stream().map(BidNotice::getBidNo).toList();
  }

  private void assertOnly(BidSearchResult result, String... expected) {
    assertThat(bidNos(result)).containsExactlyInAnyOrder(expected);
    assertThat(result.totalCount()).isEqualTo(expected.length);
  }

  private void price(String bidNo, Long estimated, Long budget) {
    fixture.insertSortable(bidNo, "000", NOTICED, null, estimated, budget);
  }

  private void closing(String bidNo, String closeAt) {
    fixture.insertSortable(bidNo, "000", NOTICED, closeAt, null, null);
  }

  private BidSearchCondition priceRange(Long min, Long max) {
    BidSearchCondition c = new BidSearchCondition();
    c.setMinPrice(min);
    c.setMaxPrice(max);
    return c;
  }

  private BidSearchCondition closeRange(LocalDate from, LocalDate to, boolean includeClosed) {
    BidSearchCondition c = new BidSearchCondition();
    c.setCloseFrom(from);
    c.setCloseTo(to);
    c.setIncludeClosed(includeClosed);
    return c;
  }

  @Test
  void 최소_예산은_이상이어서_같은_금액은_나오고_1원_모자란_금액은_빠진다() {
    price(A, 100_000_000L, null);
    price(B, 99_999_999L, null);

    BidSearchResult result = read(priceRange(100_000_000L, null));

    assertOnly(result, A);
  }

  @Test
  void 최대_예산은_이하여서_같은_금액은_나오고_1원_넘는_금액은_빠진다() {
    price(A, 100_000_000L, null);
    price(B, 100_000_001L, null);

    BidSearchResult result = read(priceRange(null, 100_000_000L));

    assertOnly(result, A);
  }

  @Test
  void 최소와_최대를_함께_주면_그_구간_안의_금액만_나온다() {
    price(A, 50_000_000L, null);
    price(B, 100_000_000L, null);
    price(C, 200_000_000L, null);
    price(D, 300_000_000L, null);

    BidSearchResult result = read(priceRange(100_000_000L, 200_000_000L));

    assertOnly(result, B, C);
  }

  private void insertNoAmountAndOne() {
    price(A, null, null);
    price(B, 0L, 0L);
    price(C, 1L, 1L);
    price(D, 50_000_000L, null);
  }

  @Test
  void 최소_예산이_0이어도_금액_없는_공고는_나오지_않는다() {
    insertNoAmountAndOne();

    BidSearchResult result = read(priceRange(0L, null));

    assertOnly(result, D);
  }

  @Test
  void 최대_예산이_아주_커도_금액_없는_공고는_나오지_않는다() {
    insertNoAmountAndOne();

    BidSearchResult result = read(priceRange(null, 999_999_999_999L));

    assertOnly(result, D);
  }

  private void insertDisplayPrices() {
    price(A, 2L, null);
    price(B, 1L, 30_000_000L);
    price(C, 1_401_818_182L, null);
  }

  @Test
  void 추정가격만_있으면_추정가격으로_범위를_판정한다() {
    insertDisplayPrices();

    BidSearchResult result = read(priceRange(2L, 2L));

    assertOnly(result, A);
  }

  @Test
  void 배정예산이_있으면_추정가격_대신_배정예산으로_범위를_판정한다() {
    insertDisplayPrices();

    BidSearchResult result = read(priceRange(30_000_000L, 30_000_000L));

    assertOnly(result, B);
  }

  @Test
  void 천억_넘는_추정가격도_최소_예산으로_걸러진다() {
    insertDisplayPrices();

    BidSearchResult result = read(priceRange(1_401_818_182L, null));

    assertOnly(result, C);
  }

  @Test
  void 마감일_시작일_0시_정각은_나오고_전날_23시59분59초는_빠진다() {
    closing(A, "2026-12-02 23:59:59");
    closing(B, "2026-12-03 00:00:00");

    BidSearchResult result = read(closeRange(LocalDate.of(2026, 12, 3), null, true));

    assertOnly(result, B);
  }

  @Test
  void 마감일_종료일_23시59분59초는_나오고_다음날_0시_정각은_빠진다() {
    closing(A, "2026-12-31 23:59:59");
    closing(B, "2027-01-01 00:00:00");

    BidSearchResult result = read(closeRange(null, LocalDate.of(2026, 12, 31), false));

    assertOnly(result, A);
  }

  @Test
  void 시작일과_종료일이_같으면_그날_하루만_나오고_마감_없음은_빠진다() {
    closing(A, "2026-12-03 00:00:00");
    closing(B, "2026-12-03 23:59:59");
    closing(C, "2026-12-04 00:00:00");
    closing(D, null);

    LocalDate day = LocalDate.of(2026, 12, 3);
    BidSearchResult result = read(closeRange(day, day, true));

    assertOnly(result, A, B);
  }

  private void insertCloseAtsAroundNow() {
    closing(A, "2026-11-30 10:00:00");
    closing(B, "2026-12-01 10:00:00");
    closing(C, "2026-12-02 10:00:00");
    closing(D, "2026-12-03 09:59:59");
    closing(E, "2026-12-03 10:00:00");
    closing(F, "2026-12-05 10:00:00");
  }

  @Test
  void 마감일_조건과_마감_지난_공고_제외를_함께_주면_지금_이후_마감만_나온다() {
    insertCloseAtsAroundNow();

    BidSearchResult result = read(closeRange(LocalDate.of(2026, 12, 1), null, false));
    BidSearchResult laterStart = read(closeRange(LocalDate.of(2026, 12, 5), null, false));

    assertOnly(result, E, F);
    assertOnly(laterStart, F);
  }

  @Test
  void 마감일_조건과_마감_지난_공고_포함을_함께_주면_시작일_이후_지난_공고도_나온다() {
    insertCloseAtsAroundNow();

    BidSearchResult result = read(closeRange(LocalDate.of(2026, 12, 1), null, true));

    assertOnly(result, B, C, D, E, F);
  }

  private void insertPAndQ() {
    fixture.insertSortable(A, "000", NOTICED, "2026-12-04 10:00:00", 900_000_000L, null);
    fixture.insertSortable(A, "001", NOTICED, "2026-12-10 10:00:00", 10_000_000L, null);
    fixture.insertSortable(B, "000", NOTICED, "2026-12-04 10:00:00", 600_000_000L, null);
  }

  @Test
  void 예산_범위는_최신_차수의_금액으로_판정한다() {
    insertPAndQ();

    BidSearchResult result = read(priceRange(500_000_000L, null));

    assertOnly(result, B);
  }

  @Test
  void 마감일_범위는_최신_차수의_마감으로_판정한다() {
    insertPAndQ();

    BidSearchResult result = read(closeRange(null, LocalDate.of(2026, 12, 5), false));

    assertOnly(result, B);
  }
}
