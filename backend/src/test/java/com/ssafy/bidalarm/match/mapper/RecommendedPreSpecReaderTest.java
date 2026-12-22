package com.ssafy.bidalarm.match.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.match.dto.RecommendedPreSpecResult;
import com.ssafy.bidalarm.match.service.RecommendedPreSpecReader;
import com.ssafy.bidalarm.match.service.RecommendedPreSpecSort;
import com.ssafy.bidalarm.prespec.domain.PreSpec;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;

/** FR-MATCH-01.6 맞춤 사전규격 조회 SQL. */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class RecommendedPreSpecReaderTest {

  private static final Instant NOW = Instant.parse("2026-12-03T01:00:00Z");
  private static final Clock KST = Clock.fixed(NOW, ZoneId.of("Asia/Seoul"));
  private static final Clock UTC = Clock.fixed(NOW, ZoneId.of("UTC"));

  @Autowired RecommendedPreSpecMapper mapper;
  @Autowired DataSource dataSource;

  MatchPreSpecFixture fixture;

  @BeforeEach
  void setUp() {
    fixture = new MatchPreSpecFixture(dataSource);
    fixture.clear();
  }

  private RecommendedPreSpecResult read(CompanyConditions conditions) {
    return read(KST, conditions, 1, 100);
  }

  private RecommendedPreSpecResult read(Clock clock, CompanyConditions c, int page, int size) {
    return new RecommendedPreSpecReader(clock, mapper)
        .read(c, RecommendedPreSpecSort.SCORE, page, size);
  }

  private CompanyConditions empty() {
    return new CompanyConditions(List.of(), List.of(), null, null, List.of(), false);
  }

  private CompanyConditions include(String... words) {
    return new CompanyConditions(List.of(words), List.of(), null, null, List.of(), false);
  }

  private CompanyConditions includeExclude(List<String> in, List<String> out) {
    return new CompanyConditions(in, out, null, null, List.of(), false);
  }

  private CompanyConditions exclude(String... words) {
    return new CompanyConditions(List.of(), List.of(words), null, null, List.of(), false);
  }

  private CompanyConditions budget(Long min, Long max) {
    return new CompanyConditions(List.of(), List.of(), min, max, List.of(), false);
  }

  private List<String> nos(RecommendedPreSpecResult result) {
    return result.items().stream().map(PreSpec::getPreSpecNo).toList();
  }

  // 케이스 1
  @Test
  void 본공고_번호가_없는_사전규격만_나온다() {
    fixture.insertWithBidNotices("N1", null);
    fixture.insertWithBidNotices("N2", "R26BK00000001");
    fixture.insertWithBidNotices("N3", "R26BK00000001,R26BK00000002");

    RecommendedPreSpecResult result = read(empty());

    assertThat(nos(result)).containsExactly("N1");
    assertThat(result.totalCount()).isEqualTo(1);
  }

  private void insertOpinionCases() {
    fixture.insertWithOpinionClose("O1", "2026-12-03 09:59:59");
    fixture.insertWithOpinionClose("O2", "2026-12-03 10:00:00");
    fixture.insertWithOpinionClose("O3", null);
  }

  // 케이스 2
  @Test
  void 의견마감이_지난_사전규격은_KST_시계에서_빠진다() {
    insertOpinionCases();

    RecommendedPreSpecResult result = read(KST, empty(), 1, 100);

    assertThat(nos(result)).containsExactly("O2", "O3");
    assertThat(result.totalCount()).isEqualTo(2);
  }

  // 케이스 2
  @Test
  void 의견마감이_지난_사전규격은_UTC_시계에서도_같은_결과다() {
    insertOpinionCases();

    RecommendedPreSpecResult result = read(UTC, empty(), 1, 100);

    assertThat(nos(result)).containsExactly("O2", "O3");
    assertThat(result.totalCount()).isEqualTo(2);
  }

  // 케이스 3
  @Test
  void 제외키워드의_모든_단어가_사업명에_있으면_관심키워드가_맞아도_빠진다() {
    fixture.insert("E1", "AI 청소 로봇", "2026-12-01 09:00:00");
    fixture.insert("E2", "AI 구축", "2026-12-01 09:00:00");
    fixture.insert("E3", "AI 건물 청소", "2026-12-01 09:00:00");
    fixture.insert("E4", "AI 폐기물 처리", "2026-12-01 09:00:00");
    fixture.insert("E5", "AI 수거 폐기물 용역", "2026-12-01 09:00:00");

    RecommendedPreSpecResult result = read(includeExclude(List.of("AI"), List.of("청소", "폐기물 수거")));

    assertThat(nos(result)).containsExactly("E2", "E4");
    assertThat(result.totalCount()).isEqualTo(2);
  }

  // 케이스 4
  @Test
  void 관심키워드는_대소문자_무시_단어_AND로_사업명만_보고_맞은_것만_등록일순으로_나온다() {
    fixture.insert("K1", "보안 AI 도입", "2026-11-01 09:00:00");
    fixture.insert("K2", "AI 학습", "2026-12-02 09:00:00");
    fixture.insert("K3", "ai보안 관제", "2026-11-02 09:00:00");
    fixture.insertWithAgency("K4", "홈페이지 구축", "AI 보안 센터", "2026-12-01 09:00:00");

    RecommendedPreSpecResult result = read(include("AI 보안"));

    assertThat(nos(result)).containsExactly("K3", "K1");
    assertThat(result.totalCount()).isEqualTo(2);
  }

  // 케이스 5
  @Test
  void 제외키워드의_퍼센트는_글자_그대로_비교한다() {
    fixture.insert("L1", "국산 100% 제품", "2026-12-01 09:00:00");
    fixture.insert("L2", "1000대 PC 구매", "2026-12-01 09:00:00");

    RecommendedPreSpecResult result = read(exclude("100%"));

    assertThat(nos(result)).containsExactly("L2");
    assertThat(result.totalCount()).isEqualTo(1);
  }

  private void insertBudgets() {
    fixture.insertWithBudget("B1", 100_000_000L);
    fixture.insertWithBudget("B2", 300_000_000L);
    fixture.insertWithBudget("B3", 99_999_999L);
    fixture.insertWithBudget("B4", 300_000_001L);
    fixture.insertWithBudget("B5", null);
    fixture.insertWithBudget("B6", 0L);
    fixture.insertWithBudget("B7", 1L);
  }

  // 케이스 6
  @Test
  void 예산_범위는_양_끝을_포함하고_금액_없음은_빠진다() {
    insertBudgets();

    RecommendedPreSpecResult result = read(budget(100_000_000L, 300_000_000L));

    assertThat(nos(result)).containsExactly("B1", "B2");
    assertThat(result.totalCount()).isEqualTo(2);
  }

  // 케이스 6
  @Test
  void 예산_하한만_있으면_하한_이상만_나온다() {
    insertBudgets();

    RecommendedPreSpecResult result = read(budget(100_000_000L, null));

    assertThat(nos(result)).containsExactly("B1", "B2", "B4");
    assertThat(result.totalCount()).isEqualTo(3);
  }

  // 케이스 6
  @Test
  void 예산_상한만_있으면_상한_이하만_나온다() {
    insertBudgets();

    RecommendedPreSpecResult result = read(budget(null, 300_000_000L));

    assertThat(nos(result)).containsExactly("B1", "B2", "B3");
    assertThat(result.totalCount()).isEqualTo(3);
  }

  // 케이스 6
  @Test
  void 예산_조건이_없으면_모두_나오고_예산은_저장된_값_그대로다() {
    insertBudgets();

    RecommendedPreSpecResult result = read(empty());

    assertThat(nos(result)).containsExactly("B1", "B2", "B3", "B4", "B5", "B6", "B7");
    assertThat(result.totalCount()).isEqualTo(7);
    assertThat(result.items())
        .extracting(PreSpec::getBudgetAmount)
        .containsExactly(100_000_000L, 300_000_000L, 99_999_999L, 300_000_001L, null, 0L, 1L);
  }

  // 케이스 7
  @Test
  void 점수가_높은_순_등록일_최신_순_번호_순으로_정렬되고_등록일_없음은_뒤로_간다() {
    fixture.insert("S1", "AI 클라우드 보안 구축", "2026-11-01 09:00:00");
    fixture.insert("S3", "클라우드 보안 관제", "2026-11-10 09:00:00");
    fixture.insert("S6", "보안 장비", "2026-12-02 09:00:00");
    fixture.insert("S2", "AI AI 플랫폼", "2026-12-02 09:00:00");
    fixture.insert("S4", "AI 학습", null);
    fixture.insert("S5", "클라우드 관리", "2026-12-03 09:00:00");

    RecommendedPreSpecResult result = read(include("AI", "클라우드", "보안"));

    assertThat(nos(result)).containsExactly("S1", "S3", "S5", "S2", "S6", "S4");
    assertThat(result.totalCount()).isEqualTo(6);
  }

  private void insertRecency() {
    fixture.insert("G1", "사업 하나", "2026-12-01 09:00:00");
    fixture.insert("G2", "사업 둘", "2026-12-02 09:00:00");
    fixture.insert("G3", "사업 셋", null);
  }

  // 케이스 8
  @Test
  void 관심분류만_있는_회사도_거르기만_하고_등록일_최신순으로_나온다() {
    insertRecency();

    RecommendedPreSpecResult result =
        read(new CompanyConditions(List.of(), List.of(), null, null, List.of("소프트웨어"), false));

    assertThat(nos(result)).containsExactly("G2", "G1", "G3");
    assertThat(result.totalCount()).isEqualTo(3);
  }

  // 케이스 8
  @Test
  void 협상계약만_보기만_켠_회사도_거르기만_하고_등록일_최신순으로_나온다() {
    insertRecency();

    RecommendedPreSpecResult result =
        read(new CompanyConditions(List.of(), List.of(), null, null, List.of(), true));

    assertThat(nos(result)).containsExactly("G2", "G1", "G3");
    assertThat(result.totalCount()).isEqualTo(3);
  }

  // 케이스 9
  @Test
  void 쪽으로_나눠도_전체_건수는_같고_이으면_전체_순서와_같다() {
    fixture.insert("T1", "AI 사업 하나", "2026-12-01 09:00:00");
    fixture.insert("T2", "AI 사업 둘", "2026-12-01 09:00:00");
    fixture.insert("T3", "AI 사업 셋", "2026-12-01 09:00:00");
    fixture.insert("T4", "사업 넷", "2026-12-02 09:00:00");
    fixture.insert("T5", "사업 다섯", "2026-12-03 08:00:00");
    fixture.insert("T6", "사업 여섯", null);
    fixture.insert("T7", "사업 일곱", null);
    CompanyConditions conditions = include("AI", "사업");

    RecommendedPreSpecResult p1 = read(KST, conditions, 1, 3);
    RecommendedPreSpecResult p2 = read(KST, conditions, 2, 3);
    RecommendedPreSpecResult p3 = read(KST, conditions, 3, 3);
    RecommendedPreSpecResult p4 = read(KST, conditions, 4, 3);

    assertThat(p1.items()).hasSize(3);
    assertThat(p2.items()).hasSize(3);
    assertThat(p3.items()).hasSize(1);
    assertThat(p4.items()).isEmpty();
    assertThat(List.of(p1, p2, p3, p4))
        .extracting(RecommendedPreSpecResult::totalCount)
        .containsExactly(7L, 7L, 7L, 7L);
    List<String> joined = new ArrayList<>();
    for (RecommendedPreSpecResult p : List.of(p1, p2, p3, p4)) {
      joined.addAll(nos(p));
    }
    assertThat(joined).containsExactly("T1", "T2", "T3", "T5", "T4", "T6", "T7");
  }

  // 케이스 10
  @Test
  void 카드에_쓰는_칸은_저장한_값_그대로_나온다() {
    fixture.insert(
        "C1",
        "AI 학습 플랫폼 구축",
        "한국정보원",
        123_456_789L,
        "2026-12-10 18:00:00",
        "2026-12-01 09:30:00",
        null,
        "https://example.com/spec/C1.hwp");

    RecommendedPreSpecResult result = read(empty());

    assertThat(result.items()).hasSize(1);
    PreSpec item = result.items().get(0);
    assertThat(item.getPreSpecNo()).isEqualTo("C1");
    assertThat(item.getTitle()).isEqualTo("AI 학습 플랫폼 구축");
    assertThat(item.getDemandAgencyName()).isEqualTo("한국정보원");
    assertThat(item.getBudgetAmount()).isEqualTo(123_456_789L);
    assertThat(item.getOpinionCloseAt()).isEqualTo(LocalDateTime.of(2026, 12, 10, 18, 0, 0));
    assertThat(item.getRegisteredAt()).isEqualTo(LocalDateTime.of(2026, 12, 1, 9, 30, 0));
    assertThat(item.getSpecDocUrl()).isEqualTo("https://example.com/spec/C1.hwp");
  }
}
