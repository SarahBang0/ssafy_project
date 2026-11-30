package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.service.BidSearchCondition;
import com.ssafy.bidalarm.bid.service.BidSearchReader;
import com.ssafy.bidalarm.bid.service.BidSearchResult;
import com.ssafy.bidalarm.bid.service.BidSort;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-BID-02.2 정렬 선택. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BidSearchReaderSortTest {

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

  private BidSearchCondition condition(BidSort sort, boolean includeClosed) {
    BidSearchCondition c = new BidSearchCondition();
    c.setSort(sort);
    c.setIncludeClosed(includeClosed);
    return c;
  }

  private List<String> bidNos(List<BidNotice> list) {
    return list.stream().map(BidNotice::getBidNo).toList();
  }

  private void insertSixCloseAts() {
    fixture.insertSortable(A, "000", NOTICED, "2026-12-05 09:00:00", null, null);
    fixture.insertSortable(B, "000", NOTICED, "2026-11-30 09:00:00", null, null);
    fixture.insertSortable(C, "000", NOTICED, "2026-12-04 09:00:00", null, null);
    fixture.insertSortable(D, "000", NOTICED, null, null, null);
    fixture.insertSortable(E, "000", NOTICED, "2026-12-03 10:00:00", null, null);
    fixture.insertSortable(F, "000", NOTICED, "2026-12-02 09:00:00", null, null);
  }

  @Test
  void 마감_임박순은_가까운_마감부터_그_다음_지난_마감_마지막에_NULL이다() {
    insertSixCloseAts();

    BidSearchResult result = read(condition(BidSort.CLOSE_AT, true));

    assertThat(bidNos(result.items())).containsExactly(E, C, A, F, B, D);
  }

  @Test
  void 마감_임박순에서_마감_지난_공고_제외면_지난_공고가_빠진다() {
    insertSixCloseAts();

    BidSearchResult result = read(condition(BidSort.CLOSE_AT, false));

    assertThat(bidNos(result.items())).containsExactly(E, C, A, D);
  }

  @Test
  void 마감이_같으면_공고번호_오름차순이고_NULL_마감끼리도_공고번호_오름차순이다() {
    fixture.insertSortable(B, "000", "2026-11-21 09:00:00", "2026-12-04 09:00:00", null, null);
    fixture.insertSortable(A, "000", "2026-11-20 09:00:00", "2026-12-04 09:00:00", null, null);
    fixture.insertSortable(D, "000", "2026-11-23 09:00:00", null, null, null);
    fixture.insertSortable(C, "000", "2026-11-22 09:00:00", null, null, null);

    BidSearchResult result = read(condition(BidSort.CLOSE_AT, false));

    assertThat(bidNos(result.items())).containsExactly(A, B, C, D);
  }

  @Test
  void 금액순은_표시_금액_큰_순서이고_금액_없음은_맨_끝에_공고번호_오름차순이다() {
    fixture.insertSortable(A, "000", NOTICED, null, 2L, null);
    fixture.insertSortable(B, "000", NOTICED, null, null, null);
    fixture.insertSortable(C, "000", NOTICED, null, 1L, 30_000_000L);
    fixture.insertSortable(D, "000", NOTICED, null, 120_000_000L, null);
    fixture.insertSortable(E, "000", NOTICED, null, 0L, 1L);
    fixture.insertSortable(F, "000", NOTICED, null, null, 50_000_000L);

    BidSearchResult result = read(condition(BidSort.PRICE, false));

    assertThat(bidNos(result.items())).containsExactly(D, F, C, A, B, E);
  }

  @Test
  void 표시_금액이_같으면_추정이든_배정이든_공고번호_오름차순이다() {
    fixture.insertSortable(B, "000", "2026-11-21 09:00:00", null, null, 50_000_000L);
    fixture.insertSortable(A, "000", "2026-11-20 09:00:00", null, 50_000_000L, null);

    BidSearchResult result = read(condition(BidSort.PRICE, false));

    assertThat(bidNos(result.items())).containsExactly(A, B);
  }

  private void insertTwoWithLatestOrd() {
    fixture.insertSortable(A, "000", NOTICED, "2026-12-04 09:00:00", 900_000_000L, null);
    fixture.insertSortable(A, "001", NOTICED, "2026-12-10 09:00:00", 10_000_000L, null);
    fixture.insertSortable(B, "000", NOTICED, "2026-12-05 09:00:00", 50_000_000L, null);
  }

  @Test
  void 마감_임박순은_최신_차수의_마감만_쓴다() {
    insertTwoWithLatestOrd();

    BidSearchResult result = read(condition(BidSort.CLOSE_AT, false));

    assertThat(bidNos(result.items())).containsExactly(B, A);
  }

  @Test
  void 금액순은_최신_차수의_금액만_쓴다() {
    insertTwoWithLatestOrd();

    BidSearchResult result = read(condition(BidSort.PRICE, false));

    assertThat(bidNos(result.items())).containsExactly(B, A);
  }

  @Test
  void 정렬을_안_주면_LATEST이고_첫_차수_공고일시_최신순이다() {
    fixture.insertSortable(A, "000", "2026-11-20 09:00:00", "2026-12-06 09:00:00", 1_000L, null);
    fixture.insertSortable(B, "000", "2026-11-22 09:00:00", "2026-12-04 09:00:00", 3_000L, null);
    fixture.insertSortable(C, "000", "2026-11-21 09:00:00", "2026-12-05 09:00:00", 2_000L, null);
    BidSearchCondition defaults = new BidSearchCondition();

    BidSearchResult result = read(defaults);

    assertThat(defaults.getSort()).isEqualTo(BidSort.LATEST);
    assertThat(bidNos(result.items())).containsExactly(B, C, A);
  }

  private void insert25Mixed() {
    for (int i = 1; i <= 25; i++) {
      String no = String.format("R26BK%08d", i);
      // 마감: 5의 배수는 NULL, 나머지는 i%4 로 12/05·12/04·12/03(지남)·12/02(지남)
      String closeAt =
          i % 5 == 0 ? null : String.format("2026-12-%02d 09:00:00", new int[] {2, 5, 4, 3}[i % 4]);
      // 금액: 4의 배수는 없음, 나머지는 i%3 로 10M·20M·30M
      Long price = i % 4 == 0 ? null : (i % 3 + 1) * 10_000_000L;
      String noticedAt = String.format("2026-11-%02d 09:00:00", i);
      fixture.insertSortable(no, "000", noticedAt, closeAt, price, null);
    }
  }

  private List<String> pagesJoined(BidSort sort) {
    List<String> joined = new ArrayList<>();
    for (int p = 1; p <= 3; p++) {
      BidSearchCondition c = condition(sort, true);
      c.setPage(p);
      c.setSize(10);
      joined.addAll(bidNos(read(c).items()));
    }
    return joined;
  }

  private List<String> onePage(BidSort sort) {
    BidSearchCondition c = condition(sort, true);
    c.setPage(1);
    c.setSize(100);
    return bidNos(read(c).items());
  }

  private static List<String> nos(int... numbers) {
    List<String> list = new ArrayList<>();
    for (int n : numbers) {
      list.add(String.format("R26BK%08d", n));
    }
    return list;
  }

  @Test
  void 마감_임박순_쪽_세_개를_이으면_전체_순서와_같고_중복_누락이_없다() {
    insert25Mixed();
    // 마감 전(12/04, 12/05) 오름차순 -> 지난 것(12/03, 12/02) 내림차순 -> NULL, 같으면 공고번호 오름차순
    List<String> expected =
        nos(
            2, 6, 14, 18, 22, 1, 9, 13, 17, 21, 3, 7, 11, 19, 23, 4, 8, 12, 16, 24, 5, 10, 15, 20,
            25);

    List<String> whole = onePage(BidSort.CLOSE_AT);
    List<String> joined = pagesJoined(BidSort.CLOSE_AT);

    assertThat(whole).containsExactlyElementsOf(expected);
    assertThat(joined).containsExactlyElementsOf(expected);
  }

  @Test
  void 금액순_쪽_세_개를_이으면_전체_순서와_같고_중복_누락이_없다() {
    insert25Mixed();
    // 30M -> 20M -> 10M -> 금액 없음, 같으면 공고번호 오름차순
    List<String> expected =
        nos(
            2, 5, 11, 14, 17, 23, 1, 7, 10, 13, 19, 22, 25, 3, 6, 9, 15, 18, 21, 4, 8, 12, 16, 20,
            24);

    List<String> whole = onePage(BidSort.PRICE);
    List<String> joined = pagesJoined(BidSort.PRICE);

    assertThat(whole).containsExactlyElementsOf(expected);
    assertThat(joined).containsExactlyElementsOf(expected);
  }
}
