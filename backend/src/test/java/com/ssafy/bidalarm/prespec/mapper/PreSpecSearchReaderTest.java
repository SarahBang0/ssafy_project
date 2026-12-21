package com.ssafy.bidalarm.prespec.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.service.BidSort;
import com.ssafy.bidalarm.prespec.domain.PreSpec;
import com.ssafy.bidalarm.prespec.service.PreSpecSearchCondition;
import com.ssafy.bidalarm.prespec.service.PreSpecSearchReader;
import com.ssafy.bidalarm.prespec.service.PreSpecSearchResult;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-BID-02.34 사전규격 검색: 기본 조회 · 숨김 · 정렬. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PreSpecSearchReaderTest {

  /** 2026-12-03 10:00 KST. */
  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-12-03T01:00:00Z"), ZoneOffset.UTC);

  private static final String A = "PS0000000001";
  private static final String B = "PS0000000002";
  private static final String C = "PS0000000003";
  private static final String D = "PS0000000004";
  private static final String E = "PS0000000005";
  private static final String F = "PS0000000006";

  @Autowired PreSpecSearchMapper mapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM watch");
    jdbc.update("DELETE FROM pre_spec");
  }

  private void insert(
      String no, String opinionCloseAt, String registeredAt, Long budget, String bidNoticeNos) {
    jdbc.update(
        "INSERT INTO pre_spec (pre_spec_no, title, budget_amount, opinion_close_at,"
            + " registered_at, bid_notice_nos, raw_json, collected_at)"
            + " VALUES (?, ?, ?, ?, ?, ?, '{}', '2026-12-03 09:00:00')",
        no,
        "사업 " + no,
        budget,
        opinionCloseAt,
        registeredAt,
        bidNoticeNos);
  }

  private PreSpecSearchResult read(Clock clock, PreSpecSearchCondition condition) {
    return new PreSpecSearchReader(clock, mapper).read(condition);
  }

  private PreSpecSearchResult read(PreSpecSearchCondition condition) {
    return read(CLOCK, condition);
  }

  private PreSpecSearchCondition closed() {
    PreSpecSearchCondition c = new PreSpecSearchCondition();
    c.setIncludeClosed(true);
    return c;
  }

  private List<String> nos(PreSpecSearchResult result) {
    return result.items().stream().map(PreSpec::getPreSpecNo).toList();
  }

  private void insertSortFixture() {
    insert(A, null, "2026-12-03 09:00:00", null, null);
    insert(B, null, "2026-12-02 09:00:00", null, null);
    insert(C, null, "2026-12-03 08:00:00", null, null);
    insert(D, null, "2026-12-03 08:00:00", null, null);
    insert(E, null, null, null, null);
  }

  private void insertCloseAtFixture() {
    insert(A, "2026-12-05 00:00:00", null, null, null);
    insert(B, "2026-12-03 10:00:00", null, null, null);
    insert(C, "2026-12-04 00:00:00", null, null, null);
    insert(D, "2026-12-02 00:00:00", null, null, null);
    insert(E, "2026-11-30 00:00:00", null, null, null);
    insert(F, null, null, null, null);
  }

  @Test
  void 기본_조건은_의견_마감이_지난_사전규격을_빼고_마감이_NULL인_것은_넣는다() {
    insert(A, "2026-12-03 09:59:59", null, null, null);
    insert(B, "2026-12-03 10:00:00", null, null, null);
    insert(C, null, null, null, null);

    PreSpecSearchResult result = read(new PreSpecSearchCondition());

    assertThat(nos(result)).containsExactlyInAnyOrder(B, C);
    assertThat(result.totalCount()).isEqualTo(2);
  }

  @Test
  void 마감_지난_것_포함이면_마감이_지난_사전규격도_나온다() {
    insert(A, "2026-12-03 09:59:59", null, null, null);
    insert(B, "2026-12-03 10:00:00", null, null, null);
    insert(C, null, null, null, null);

    PreSpecSearchResult result = read(closed());

    assertThat(nos(result)).containsExactlyInAnyOrder(A, B, C);
    assertThat(result.totalCount()).isEqualTo(3);
  }

  @Test
  void 마감_기준은_KST이고_시계가_UTC여도_한국_시각으로_비교한다() {
    Clock clock = Clock.fixed(Instant.parse("2026-12-03T15:30:00Z"), ZoneOffset.UTC);
    insert(A, "2026-12-04 00:00:00", null, null, null);
    insert(B, "2026-12-04 01:00:00", null, null, null);

    PreSpecSearchResult result = read(clock, new PreSpecSearchCondition());

    assertThat(nos(result)).containsExactly(B);
  }

  @Test
  void 본공고_번호가_있는_사전규격은_마감_지난_것_포함이어도_나오지_않는다() {
    insert(A, "2026-12-01 00:00:00", null, null, "R26BK01736987");
    insert(B, "2026-12-01 00:00:00", null, null, null);

    PreSpecSearchResult result = read(closed());

    assertThat(nos(result)).containsExactly(B);
    assertThat(result.totalCount()).isEqualTo(1);
  }

  @Test
  void 최신순은_등록일_내림차순이고_같으면_번호_오름차순이며_등록일_NULL은_맨_뒤다() {
    insertSortFixture();
    PreSpecSearchCondition condition = new PreSpecSearchCondition();
    condition.setSort(BidSort.LATEST);

    PreSpecSearchResult result = read(condition);

    assertThat(nos(result)).containsExactly(A, C, D, B, E);
  }

  @Test
  void 마감임박순_포함이면_안_지난_것을_가까운_순으로_먼저_그다음_지난_것을_최근_순으로_NULL은_맨_뒤다() {
    insertCloseAtFixture();
    PreSpecSearchCondition condition = closed();
    condition.setSort(BidSort.CLOSE_AT);

    PreSpecSearchResult result = read(condition);

    assertThat(nos(result)).containsExactly(B, C, A, D, E, F);
  }

  @Test
  void 마감임박순_기본이면_지난_것은_빠지고_안_지난_것과_NULL만_나온다() {
    insertCloseAtFixture();
    PreSpecSearchCondition condition = new PreSpecSearchCondition();
    condition.setSort(BidSort.CLOSE_AT);

    PreSpecSearchResult result = read(condition);

    assertThat(nos(result)).containsExactly(B, C, A, F);
  }

  @Test
  void 금액순은_예산_내림차순이고_1원_0원_NULL은_번호_오름차순으로_뒤에_둔다() {
    insert(A, null, null, 1L, null);
    insert(B, null, null, 120_000_000L, null);
    insert(C, null, null, 0L, null);
    insert(D, null, null, 50_000_000L, null);
    insert(E, null, null, 2L, null);
    insert(F, null, null, null, null);
    PreSpecSearchCondition condition = new PreSpecSearchCondition();
    condition.setSort(BidSort.PRICE);

    PreSpecSearchResult result = read(condition);

    assertThat(nos(result)).containsExactly(B, D, E, A, C, F);
  }

  @Test
  void 정렬을_주지_않으면_최신순으로_나온다() {
    insertSortFixture();

    PreSpecSearchResult result = read(new PreSpecSearchCondition());

    assertThat(nos(result)).containsExactly(A, C, D, B, E);
  }
}
