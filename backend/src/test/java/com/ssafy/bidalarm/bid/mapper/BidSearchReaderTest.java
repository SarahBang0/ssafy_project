package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.service.BidSearchCondition;
import com.ssafy.bidalarm.bid.service.BidSearchReader;
import com.ssafy.bidalarm.bid.service.BidSearchResult;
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

/** FR-BID-02.1 기본 목록. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BidSearchReaderTest {

  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-12-03T01:00:00Z"), ZoneOffset.UTC);

  private static final String A = "R26BK00000001";
  private static final String B = "R26BK00000002";
  private static final String C = "R26BK00000003";
  private static final String D = "R26BK00000004";
  private static final String E = "R26BK00000005";
  private static final String F = "R26BK00000006";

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

  private BidSearchResult read(Clock clock, BidSearchCondition condition) {
    return new BidSearchReader(clock, mapper).read(condition);
  }

  private BidSearchResult read(BidSearchCondition condition) {
    return read(CLOCK, condition);
  }

  private BidSearchCondition page(int page, int size) {
    BidSearchCondition c = new BidSearchCondition();
    c.setPage(page);
    c.setSize(size);
    return c;
  }

  private List<String> bidNos(List<BidNotice> list) {
    return list.stream().map(BidNotice::getBidNo).toList();
  }

  private void insert25() {
    for (int i = 1; i <= 25; i++) {
      String no = String.format("R26BK%08d", i);
      fixture.insertTimed(no, "000", "ACTIVE", String.format("2026-11-%02d 09:00:00", i), null);
    }
  }

  @Test
  void 같은_공고의_000과_001이_있으면_한_번만_나오고_행은_001이다() {
    fixture.insertTimed(A, "000", "ACTIVE", "2026-12-03 08:00:00", null);
    fixture.insertTimed(A, "001", "ACTIVE", "2026-12-03 09:00:00", null);

    BidSearchResult result = read(new BidSearchCondition());

    assertThat(bidNos(result.items())).containsExactly(A);
    assertThat(result.items().get(0).getBidOrd()).isEqualTo("001");
    assertThat(result.totalCount()).isEqualTo(1);
  }

  @Test
  void 최신_차수가_CANCELED이면_000이_대신_나오지_않는다() {
    fixture.insertTimed(A, "000", "ACTIVE", "2026-12-03 08:00:00", null);
    fixture.insertTimed(A, "001", "CANCELED", "2026-12-03 09:00:00", null);
    fixture.insertTimed(B, "000", "ACTIVE", "2026-12-03 08:00:00", null);

    BidSearchResult result = read(new BidSearchCondition());

    assertThat(bidNos(result.items())).containsExactly(B);
    assertThat(result.totalCount()).isEqualTo(1);
  }

  @Test
  void 기본_조건은_지금보다_마감이_지난_공고를_빼고_마감이_NULL인_공고는_넣는다() {
    fixture.insertTimed(A, "000", "ACTIVE", "2026-12-03 08:00:00", "2026-12-03 09:59:59");
    fixture.insertTimed(B, "000", "ACTIVE", "2026-12-03 08:00:00", "2026-12-03 10:00:00");
    fixture.insertTimed(C, "000", "ACTIVE", "2026-12-03 08:00:00", null);

    BidSearchResult result = read(new BidSearchCondition());

    assertThat(bidNos(result.items())).containsExactlyInAnyOrder(B, C);
    assertThat(result.totalCount()).isEqualTo(2);
  }

  @Test
  void 마감_지난_공고_포함이면_마감_지난_공고도_나오지만_취소_공고는_나오지_않는다() {
    fixture.insertTimed(A, "000", "ACTIVE", "2026-12-03 08:00:00", "2026-12-03 09:59:59");
    fixture.insertTimed(B, "000", "ACTIVE", "2026-12-03 08:00:00", "2026-12-03 10:00:00");
    fixture.insertTimed(C, "000", "ACTIVE", "2026-12-03 08:00:00", null);
    fixture.insertTimed(D, "000", "ACTIVE", "2026-12-03 08:00:00", null);
    fixture.insertTimed(D, "001", "CANCELED", "2026-12-03 08:30:00", null);
    BidSearchCondition condition = new BidSearchCondition();
    condition.setIncludeClosed(true);

    BidSearchResult result = read(condition);

    assertThat(bidNos(result.items())).containsExactlyInAnyOrder(A, B, C);
    assertThat(result.totalCount()).isEqualTo(3);
  }

  @Test
  void 시계가_KST_자정을_넘기면_새_날짜_시각으로_마감을_판정한다() {
    Clock clock = Clock.fixed(Instant.parse("2026-12-03T15:30:00Z"), ZoneOffset.UTC);
    fixture.insertTimed(A, "000", "ACTIVE", "2026-12-03 08:00:00", "2026-12-04 00:00:00");
    fixture.insertTimed(B, "000", "ACTIVE", "2026-12-03 08:00:00", "2026-12-04 00:30:00");

    BidSearchResult result = read(clock, new BidSearchCondition());

    assertThat(bidNos(result.items())).containsExactly(B);
    assertThat(result.totalCount()).isEqualTo(1);
  }

  @Test
  void 첫_차수_공고일시_내림차순_같으면_공고번호_오름차순_NULL과_000없음은_맨_뒤로_나온다() {
    fixture.insertTimed(A, "000", "ACTIVE", "2026-12-03 09:00:00", null);
    fixture.insertTimed(B, "000", "ACTIVE", "2026-12-02 09:00:00", null);
    fixture.insertTimed(C, "000", "ACTIVE", "2026-12-03 08:00:00", null);
    fixture.insertTimed(D, "000", "ACTIVE", "2026-12-03 08:00:00", null);
    fixture.insertTimed(E, "001", "ACTIVE", "2026-12-03 09:59:00", null);
    fixture.insertTimed(F, "000", "ACTIVE", null, null);

    BidSearchResult result = read(new BidSearchCondition());

    assertThat(bidNos(result.items())).containsExactly(A, C, D, B, E, F);
  }

  @Test
  void 정렬은_첫_차수_공고일시_기준이고_변경_시각으로_위로_오지_않는다() {
    String g = "R26BK00000007";
    String h = "R26BK00000008";
    String i = "R26BK00000009";
    fixture.insertTimed(g, "000", "ACTIVE", "2026-12-01 09:00:00", null);
    fixture.insertTimed(g, "001", "ACTIVE", "2026-12-03 09:30:00", null);
    fixture.insertTimed(h, "000", "ACTIVE", "2026-12-02 09:00:00", null);
    fixture.insertTimed(i, "000", "ACTIVE", "2026-11-30 09:00:00", null);

    BidSearchResult result = read(new BidSearchCondition());

    assertThat(bidNos(result.items())).containsExactly(h, g, i);
  }

  @Test
  void 쪽_크기_10이면_3쪽은_5건_4쪽과_아주_큰_쪽은_빈_목록이고_건수는_모두_25다() {
    insert25();

    BidSearchResult third = read(page(3, 10));
    BidSearchResult fourth = read(page(4, 10));
    BidSearchResult huge = read(page(Integer.MAX_VALUE, 10));

    assertThat(third.items()).hasSize(5);
    assertThat(fourth.items()).isEmpty();
    assertThat(huge.items()).isEmpty();
    assertThat(List.of(third.totalCount(), fourth.totalCount(), huge.totalCount()))
        .containsExactly(25L, 25L, 25L);
  }

  @Test
  void 쪽을_이어_붙인_순서는_한_번에_읽은_순서와_같다() {
    insert25();
    List<String> joined = new ArrayList<>();
    for (int p = 1; p <= 3; p++) {
      joined.addAll(bidNos(read(page(p, 10)).items()));
    }

    List<String> whole = bidNos(read(page(1, 100)).items());

    assertThat(joined).hasSize(25).doesNotHaveDuplicates().containsExactlyElementsOf(whole);
  }

  @Test
  void 공고가_없으면_빈_목록과_건수_0이다() {
    BidSearchResult result = read(new BidSearchCondition());

    assertThat(result.items()).isEmpty();
    assertThat(result.totalCount()).isZero();
  }
}
