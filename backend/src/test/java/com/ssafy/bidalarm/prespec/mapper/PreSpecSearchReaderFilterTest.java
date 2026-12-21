package com.ssafy.bidalarm.prespec.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.prespec.domain.PreSpec;
import com.ssafy.bidalarm.prespec.service.PreSpecSearchCondition;
import com.ssafy.bidalarm.prespec.service.PreSpecSearchReader;
import com.ssafy.bidalarm.prespec.service.PreSpecSearchResult;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-BID-02.35 사전규격 검색: 조건 · 쪽 나누기. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PreSpecSearchReaderFilterTest {

  /** 2026-12-03 10:00 KST. */
  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-12-03T01:00:00Z"), ZoneOffset.UTC);

  @Autowired PreSpecSearchMapper mapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM watch");
    jdbc.update("DELETE FROM pre_spec");
  }

  private static String no(int n) {
    return String.format("PS%010d", n);
  }

  private void insert(
      String no,
      String title,
      String demandAgency,
      String orderAgency,
      Long budget,
      String opinionCloseAt,
      String registeredAt) {
    jdbc.update(
        "INSERT INTO pre_spec (pre_spec_no, title, demand_agency_name, order_agency_name,"
            + " budget_amount, opinion_close_at, registered_at, raw_json, collected_at)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?, '{}', '2026-12-03 09:00:00')",
        no,
        title,
        demandAgency,
        orderAgency,
        budget,
        opinionCloseAt,
        registeredAt);
  }

  private void insertTitle(int n, String title, String demandAgency) {
    insert(no(n), title, demandAgency, null, null, null, null);
  }

  private void insertBudget(int n, Long budget) {
    insert(no(n), "사업 " + n, null, null, budget, null, null);
  }

  private void insertClose(int n, String closeAt) {
    insert(no(n), "사업 " + n, null, null, null, closeAt, null);
  }

  private PreSpecSearchResult read(Consumer<PreSpecSearchCondition> setter) {
    PreSpecSearchCondition c = new PreSpecSearchCondition();
    c.setIncludeClosed(true);
    setter.accept(c);
    return new PreSpecSearchReader(CLOCK, mapper).read(c);
  }

  private List<String> nos(PreSpecSearchResult result) {
    return result.items().stream().map(PreSpec::getPreSpecNo).toList();
  }

  private List<String> byKeyword(String keyword) {
    return nos(read(c -> c.setKeyword(keyword)));
  }

  private List<String> byAgency(String agency) {
    return nos(read(c -> c.setAgency(agency)));
  }

  private void insertKeywordFixture() {
    insertTitle(1, "스마트 시스템 구축", null);
    insertTitle(2, "시스템 통합 구축", null);
    insertTitle(3, "ICT 서비스", null);
    insertTitle(4, "100% 국산", null);
    insertTitle(5, "1000 장비", null);
    insertTitle(6, "axb", null);
    insertTitle(7, "물품 구매", "시스템");
  }

  @Test
  void 키워드는_제목에_모든_낱말이_들어간_것만_찾고_수요기관만_맞는_것은_빼며_대소문자_퍼센트_밑줄은_글자_그대로다() {
    insertKeywordFixture();

    assertThat(byKeyword("구축  시스템")).containsExactlyInAnyOrder(no(1), no(2));
    assertThat(byKeyword("ict")).containsExactly(no(3));
    assertThat(byKeyword("100%")).containsExactly(no(4));
    assertThat(byKeyword("a_b")).isEmpty();
  }

  @Test
  void 키워드의_전각_공백도_낱말_구분이고_공백뿐이거나_없으면_조건_없음이다() {
    insertKeywordFixture();

    assertThat(byKeyword("시스템　구축")).containsExactlyInAnyOrder(no(1), no(2));
    assertThat(byKeyword("  ")).hasSize(7);
    assertThat(byKeyword("　")).hasSize(7);
    assertThat(byKeyword(null)).hasSize(7);
  }

  @Test
  void 기관은_수요기관명에_포함된_것만_찾고_발주기관만_맞는_것과_NULL은_빠지며_가운데_공백은_무시한다() {
    insert(no(1), "사업 1", "서울특별시", null, null, null, null);
    insert(no(2), "사업 2", "서울 특별시", null, null, null, null);
    insert(no(3), "사업 3", null, "서울시", null, null, null);
    insert(no(4), "사업 4", null, null, null, null, null);

    assertThat(byAgency("서울")).containsExactlyInAnyOrder(no(1), no(2));
    assertThat(byAgency("서울  특별시")).containsExactlyInAnyOrder(no(1), no(2));
    assertThat(byAgency("부산")).isEmpty();
  }

  @Test
  void 금액_조건은_1원_이하와_NULL을_빼고_양끝을_포함하여_거른다() {
    insertBudget(1, 100_000_000L);
    insertBudget(2, 99_999_999L);
    insertBudget(3, 2L);
    insertBudget(4, 1L);
    insertBudget(5, 0L);
    insertBudget(6, null);

    assertThat(nos(read(c -> c.setMinPrice(100_000_000L)))).containsExactly(no(1));
    assertThat(nos(read(c -> c.setMaxPrice(2L)))).containsExactly(no(3));
    assertThat(
            nos(
                read(
                    c -> {
                      c.setMinPrice(2L);
                      c.setMaxPrice(2L);
                    })))
        .containsExactly(no(3));
    assertThat(nos(read(c -> c.setMinPrice(0L)))).containsExactlyInAnyOrder(no(1), no(2), no(3));
  }

  @Test
  void 마감일_조건은_시작일_0시부터_종료일_다음날_0시_전까지이고_NULL은_빠진다() {
    insertClose(1, "2026-12-02 23:59:59");
    insertClose(2, "2026-12-03 00:00:00");
    insertClose(3, "2026-12-31 23:59:59");
    insertClose(4, "2027-01-01 00:00:00");
    insertClose(5, null);

    assertThat(nos(read(c -> c.setCloseFrom(LocalDate.of(2026, 12, 3)))))
        .containsExactlyInAnyOrder(no(2), no(3), no(4));
    assertThat(nos(read(c -> c.setCloseTo(LocalDate.of(2026, 12, 31)))))
        .containsExactlyInAnyOrder(no(1), no(2), no(3));
  }

  @Test
  void 마감일_조건과_마감_지난_것_포함_여부가_함께_적용된다() {
    insertClose(1, "2026-12-01 00:00:00");
    insertClose(2, "2026-12-02 00:00:00");
    insertClose(3, "2026-12-04 00:00:00");

    PreSpecSearchResult excluded =
        read(
            c -> {
              c.setCloseFrom(LocalDate.of(2026, 12, 1));
              c.setIncludeClosed(false);
            });
    PreSpecSearchResult included =
        read(
            c -> {
              c.setCloseFrom(LocalDate.of(2026, 12, 1));
              c.setIncludeClosed(true);
            });

    assertThat(nos(excluded)).containsExactly(no(3));
    assertThat(nos(included)).containsExactlyInAnyOrder(no(1), no(2), no(3));
  }

  private void applyAll(PreSpecSearchCondition c) {
    c.setKeyword("시스템");
    c.setAgency("서울");
    c.setMinPrice(1000L);
    c.setMaxPrice(5000L);
    c.setCloseFrom(LocalDate.of(2026, 12, 10));
    c.setCloseTo(LocalDate.of(2026, 12, 20));
  }

  private void insertAllConditionsFixture() {
    insert(no(1), "시스템 구축", "서울특별시", null, 3000L, "2026-12-15 12:00:00", null);
    insert(no(2), "물품 구매", "서울특별시", null, 3000L, "2026-12-15 12:00:00", null);
    insert(no(3), "시스템 구축", "부산광역시", null, 3000L, "2026-12-15 12:00:00", null);
    insert(no(4), "시스템 구축", "서울특별시", null, 9000L, "2026-12-15 12:00:00", null);
    insert(no(5), "시스템 구축", "서울특별시", null, 3000L, "2026-12-25 12:00:00", null);
  }

  @Test
  void 네_조건을_모두_주면_모두_맞는_사전규격만_나온다() {
    insertAllConditionsFixture();

    PreSpecSearchResult result = read(this::applyAll);

    assertThat(nos(result)).containsExactly(no(1));
    assertThat(result.totalCount()).isEqualTo(1);
  }

  @Test
  void 모두_안_맞는_조건이면_빈_목록과_0건이다() {
    insertAllConditionsFixture();

    PreSpecSearchResult result = read(c -> c.setKeyword("존재하지않는낱말"));

    assertThat(result.items()).isEmpty();
    assertThat(result.totalCount()).isZero();
  }

  private void insertPagingFixture() {
    for (int i = 1; i <= 25; i++) {
      insert(no(i), "사업 " + i, null, null, null, null, String.format("2026-12-01 09:%02d:00", i));
    }
  }

  private PreSpecSearchResult readPage(int page) {
    return read(
        c -> {
          c.setSize(10);
          c.setPage(page);
        });
  }

  @Test
  void 쪽_나누기는_마지막_쪽이_남은_건수이고_범위를_넘으면_빈_목록이며_전체_건수는_같다() {
    insertPagingFixture();

    PreSpecSearchResult page3 = readPage(3);

    assertThat(page3.items()).hasSize(5);
    assertThat(readPage(4).items()).isEmpty();
    assertThat(readPage(Integer.MAX_VALUE).items()).isEmpty();
    assertThat(List.of(readPage(2), page3, readPage(4), readPage(Integer.MAX_VALUE)))
        .allSatisfy(r -> assertThat(r.totalCount()).isEqualTo(25));
  }

  @Test
  void 쪽을_이으면_전체_순서와_같고_중복과_누락이_없다() {
    insertPagingFixture();

    List<String> joined = new ArrayList<>();
    for (int page = 1; page <= 3; page++) {
      joined.addAll(nos(readPage(page)));
    }
    List<String> all = nos(read(c -> c.setSize(100)));

    assertThat(joined).hasSize(25).doesNotHaveDuplicates().isEqualTo(all);
  }
}
