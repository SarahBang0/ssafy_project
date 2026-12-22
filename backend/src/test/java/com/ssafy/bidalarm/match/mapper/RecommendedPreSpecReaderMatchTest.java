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

/** FR-MATCH-01.20 맞춤 사전규격: 관심 키워드로 거르기 SQL (D-74). */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class RecommendedPreSpecReaderMatchTest {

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

  private RecommendedPreSpecResult read(CompanyConditions conditions) {
    return new RecommendedPreSpecReader(KST, mapper)
        .read(conditions, RecommendedPreSpecSort.SCORE, 1, 100);
  }

  private CompanyConditions conditions(
      List<String> include,
      List<String> exclude,
      Long budgetMin,
      Long budgetMax,
      List<String> categories) {
    return new CompanyConditions(include, exclude, budgetMin, budgetMax, categories, false);
  }

  private List<String> nos(RecommendedPreSpecResult result) {
    return result.items().stream().map(PreSpec::getPreSpecNo).toList();
  }

  private void insertWithBudget(String no, String title, String registeredAt, Long budget) {
    fixture.insert(no, title, null, budget, null, registeredAt, null, null);
  }

  // 케이스 1
  @Test
  void 관심키워드가_맞은_사전규격만_나온다() {
    insertWithBudget("A1", "클라우드 구축", "2026-12-01 09:00:00", 50_000_000L);
    insertWithBudget("A2", "클라우드 플랫폼 도입", "2026-12-02 09:00:00", 50_000_000L);
    insertWithBudget("A3", "청사 청소", "2026-12-03 08:00:00", 50_000_000L);

    RecommendedPreSpecResult result =
        read(conditions(List.of("클라우드"), List.of(), 10_000_000L, 100_000_000L, List.of()));

    assertThat(nos(result)).containsExactly("A2", "A1");
    assertThat(result.totalCount()).isEqualTo(2);
  }

  // 케이스 2
  @Test
  void 키워드_없이_예산만_저장하면_예산_안_사전규격이_모두_최신순으로_나온다() {
    insertWithBudget("B1", "클라우드 구축", "2026-12-01 09:00:00", 50_000_000L);
    insertWithBudget("B2", "청사 청소", "2026-12-03 08:00:00", 50_000_000L);
    insertWithBudget("B3", "홈페이지 개편", "2026-12-02 09:00:00", 50_000_000L);

    RecommendedPreSpecResult result =
        read(conditions(List.of(), List.of(), 10_000_000L, 100_000_000L, List.of()));

    assertThat(nos(result)).containsExactly("B2", "B3", "B1");
    assertThat(result.totalCount()).isEqualTo(3);
  }

  // 케이스 3
  @Test
  void 관심분류가_있어도_사전규격은_관심키워드가_맞은_것만_나온다() {
    fixture.insert("C1", "클라우드 구축", "2026-12-01 09:00:00");
    fixture.insert("C2", "홈페이지 개편", "2026-12-02 09:00:00");

    RecommendedPreSpecResult result =
        read(conditions(List.of("클라우드"), List.of(), null, null, List.of("소프트웨어")));

    assertThat(nos(result)).containsExactly("C1");
    assertThat(result.totalCount()).isEqualTo(1);
  }

  // 케이스 4
  @Test
  void 관심키워드가_여러_개면_하나만_맞아도_나오고_공백_키워드는_모든_단어가_있어야_한다() {
    fixture.insert("D1", "보안 강화 AI 도입", "2026-12-01 09:00:00");
    fixture.insert("D2", "클라우드 구축", "2026-12-01 09:00:00");
    fixture.insert("D3", "AI 학습", "2026-12-01 09:00:00");

    RecommendedPreSpecResult result =
        read(conditions(List.of("AI 보안", "클라우드"), List.of(), null, null, List.of()));

    assertThat(nos(result)).containsExactly("D1", "D2");
    assertThat(result.totalCount()).isEqualTo(2);
  }

  // 케이스 5 ① (회귀 보호)
  @Test
  void 키워드가_맞아도_제외키워드가_있으면_나오지_않는다() {
    fixture.insert("E1", "클라우드 구축", "2026-12-01 09:00:00");
    fixture.insert("E2", "클라우드 외주 개발", "2026-12-02 09:00:00");

    RecommendedPreSpecResult result =
        read(conditions(List.of("클라우드"), List.of("외주"), null, null, List.of()));

    assertThat(nos(result)).containsExactly("E1");
    assertThat(result.totalCount()).isEqualTo(1);
  }

  // 케이스 5 ② (회귀 보호)
  @Test
  void 키워드가_맞아도_예산_밖이면_나오지_않는다() {
    insertWithBudget("F1", "클라우드 구축", "2026-12-01 09:00:00", 50_000_000L);
    insertWithBudget("F2", "클라우드 도입", "2026-12-02 09:00:00", 500_000_000L);

    RecommendedPreSpecResult result =
        read(conditions(List.of("클라우드"), List.of(), null, 100_000_000L, List.of()));

    assertThat(nos(result)).containsExactly("F1");
    assertThat(result.totalCount()).isEqualTo(1);
  }
}
