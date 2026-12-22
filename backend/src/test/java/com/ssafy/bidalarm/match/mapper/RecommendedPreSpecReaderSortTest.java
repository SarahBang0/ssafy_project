package com.ssafy.bidalarm.match.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.match.dto.RecommendedPreSpecResult;
import com.ssafy.bidalarm.match.service.RecommendedPreSpecReader;
import com.ssafy.bidalarm.match.service.RecommendedPreSpecSort;
import com.ssafy.bidalarm.prespec.domain.PreSpec;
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

/** FR-MATCH-01.28 맞춤 사전규격 sort 4가지 SQL. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class RecommendedPreSpecReaderSortTest {

  private static final Clock KST =
      Clock.fixed(Instant.parse("2026-12-03T01:00:00Z"), ZoneId.of("Asia/Seoul"));

  @Autowired RecommendedPreSpecMapper mapper;
  @Autowired DataSource dataSource;

  MatchPreSpecFixture fixture;

  @BeforeEach
  void setUp() {
    fixture = new MatchPreSpecFixture(dataSource);
    fixture.clear();
  }

  private RecommendedPreSpecResult read(CompanyConditions c, RecommendedPreSpecSort sort) {
    return new RecommendedPreSpecReader(KST, mapper).read(c, sort, 1, 100);
  }

  private CompanyConditions include(String... words) {
    return new CompanyConditions(List.of(words), List.of(), null, null, List.of(), false);
  }

  private CompanyConditions empty() {
    return new CompanyConditions(List.of(), List.of(), null, null, List.of(), false);
  }

  private List<String> nos(RecommendedPreSpecResult result) {
    return result.items().stream().map(PreSpec::getPreSpecNo).toList();
  }

  private void insert(String no, String title, Long budget, String close, String registered) {
    fixture.insert(no, title, null, budget, close, registered, null, null);
  }

  // 케이스 1 (회귀 보호)
  @Test
  void SCORE는_지금_순서_그대로_점수_등록일_최신_번호순이다() {
    insert("S1", "AI 클라우드 보안 구축", null, null, "2026-11-01 09:00:00");
    insert("S3", "클라우드 보안 관제", null, null, "2026-11-10 09:00:00");
    insert("S6", "보안 장비", null, null, "2026-12-02 09:00:00");
    insert("S2", "AI AI 플랫폼", null, null, "2026-12-02 09:00:00");
    insert("S4", "AI 학습", null, null, null);
    insert("S5", "클라우드 관리", null, null, "2026-12-03 09:00:00");

    RecommendedPreSpecResult result =
        read(include("AI", "클라우드", "보안"), RecommendedPreSpecSort.SCORE);

    assertThat(nos(result)).containsExactly("S1", "S3", "S5", "S2", "S6", "S4");
  }

  // 케이스 2
  @Test
  void LATEST는_등록일_최신순이고_등록일_없음은_뒤이며_점수와_무관하다() {
    insert("L1", "AI 보안 구축", null, null, "2026-11-01 09:00:00");
    insert("L2", "AI 학습", null, null, "2026-12-02 09:00:00");
    insert("L3", "AI 플랫폼", null, null, null);
    insert("L4", "보안 관제", null, null, "2026-11-20 09:00:00");

    RecommendedPreSpecResult result = read(include("AI", "보안"), RecommendedPreSpecSort.LATEST);

    assertThat(nos(result)).containsExactly("L2", "L4", "L1", "L3");
  }

  // 케이스 3
  @Test
  void CLOSE_AT은_의견마감이_가까운순이고_마감_없음은_뒤이며_점수와_무관하다() {
    insert("C1", "AI 보안 구축", null, "2026-12-20 10:00:00", "2026-12-01 09:00:00");
    insert("C2", "AI 학습", null, "2026-12-05 10:00:00", "2026-12-01 09:00:00");
    insert("C3", "AI 플랫폼", null, null, "2026-12-01 09:00:00");
    insert("C4", "보안 관제", null, "2026-12-10 10:00:00", "2026-12-01 09:00:00");

    RecommendedPreSpecResult result = read(include("AI", "보안"), RecommendedPreSpecSort.CLOSE_AT);

    assertThat(nos(result)).containsExactly("C2", "C4", "C1", "C3");
  }

  // 케이스 4
  @Test
  void PRICE는_금액_높은순이고_금액_1원은_표시_금액_없음으로_뒤다() {
    insert("P1", "AI 보안 구축", 100_000_000L, null, "2026-12-01 09:00:00");
    insert("P2", "AI 학습", 300_000_000L, null, "2026-12-01 09:00:00");
    insert("P3", "AI 플랫폼", 1L, null, "2026-12-03 09:00:00");
    insert("P4", "보안 관제", 200_000_000L, null, "2026-12-01 09:00:00");

    RecommendedPreSpecResult result = read(include("AI", "보안"), RecommendedPreSpecSort.PRICE);

    assertThat(nos(result)).containsExactly("P2", "P4", "P1", "P3");
  }

  // 케이스 5
  @Test
  void CLOSE_AT은_마감이_같으면_번호_오름차순이다() {
    insert("X3", "사업", null, "2026-12-10 10:00:00", "2026-12-03 09:00:00");
    insert("X1", "사업", null, "2026-12-10 10:00:00", "2026-12-01 09:00:00");
    insert("X2", "사업", null, "2026-12-10 10:00:00", "2026-12-02 09:00:00");

    RecommendedPreSpecResult result = read(empty(), RecommendedPreSpecSort.CLOSE_AT);

    assertThat(nos(result)).containsExactly("X1", "X2", "X3");
  }

  // 케이스 5
  @Test
  void PRICE는_금액이_같으면_번호_오름차순이다() {
    insert("Y3", "사업", 100_000_000L, null, "2026-12-03 09:00:00");
    insert("Y1", "사업", 100_000_000L, null, "2026-12-01 09:00:00");
    insert("Y2", "사업", 100_000_000L, null, "2026-12-02 09:00:00");

    RecommendedPreSpecResult result = read(empty(), RecommendedPreSpecSort.PRICE);

    assertThat(nos(result)).containsExactly("Y1", "Y2", "Y3");
  }

  // 케이스 6
  @Test
  void 거르기와_전체_건수는_sort와_관계없이_같다() {
    insert("F1", "AI 구축", 200_000_000L, "2026-12-10 10:00:00", "2026-12-01 09:00:00");
    insert("F2", "AI 청소", 200_000_000L, "2026-12-10 10:00:00", "2026-12-01 09:00:00");
    insert("F3", "AI 구축", 200_000_000L, "2026-12-02 10:00:00", "2026-12-01 09:00:00");
    insert("F4", "AI 구축", 900_000_000L, "2026-12-10 10:00:00", "2026-12-01 09:00:00");
    insert("F5", "AI 구축", 300_000_000L, "2026-12-11 10:00:00", null);
    insert("F6", "AI 구축", 1L, "2026-12-11 10:00:00", "2026-12-02 09:00:00");
    CompanyConditions conditions =
        new CompanyConditions(
            List.of("AI"), List.of("청소"), 100_000_000L, 500_000_000L, List.of(), false);

    for (RecommendedPreSpecSort sort : RecommendedPreSpecSort.values()) {
      RecommendedPreSpecResult result = read(conditions, sort);

      assertThat(nos(result)).as(sort.name()).containsExactlyInAnyOrder("F1", "F5");
      assertThat(result.totalCount()).as(sort.name()).isEqualTo(2);
    }
  }
}
