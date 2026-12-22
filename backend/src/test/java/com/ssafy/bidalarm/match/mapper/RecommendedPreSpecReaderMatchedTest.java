package com.ssafy.bidalarm.match.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.match.domain.ScoredPreSpec;
import com.ssafy.bidalarm.match.dto.RecommendedPreSpecResult;
import com.ssafy.bidalarm.match.service.RecommendedPreSpecReader;
import com.ssafy.bidalarm.match.service.RecommendedPreSpecSort;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;

/** FR-MATCH-02.3 맞춤 사전규격 SQL: 키워드별 맞음 글자(matchFlags). */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class RecommendedPreSpecReaderMatchedTest {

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

  private CompanyConditions conditions(List<String> include, List<String> exclude) {
    return new CompanyConditions(include, exclude, null, null, List.of(), false);
  }

  private ScoredPreSpec item(RecommendedPreSpecResult result, String no) {
    return result.items().stream()
        .filter(i -> i.getPreSpecNo().equals(no))
        .map(i -> (ScoredPreSpec) i)
        .findFirst()
        .orElseThrow();
  }

  // 케이스 1
  @Test
  @DisplayName("케이스1: 관심 키워드별로 맞으면 1, 아니면 0인 글자가 키워드 순서대로 나온다")
  void 키워드별_맞음_글자가_키워드_순서대로_나온다() {
    fixture.insert("P1", "AI 보안 관제", "2026-12-01 09:00:00");
    fixture.insert("P2", "AI 플랫폼", "2026-12-01 09:00:00");
    fixture.insert("P3", "보안 점검", "2026-12-01 09:00:00");

    RecommendedPreSpecResult result = read(conditions(List.of("AI", "보안"), List.of()));

    assertThat(item(result, "P1").getMatchFlags()).isEqualTo("11");
    assertThat(item(result, "P2").getMatchFlags()).isEqualTo("10");
    assertThat(item(result, "P3").getMatchFlags()).isEqualTo("01");
  }

  // 케이스 2
  @Test
  @DisplayName("케이스2: 공백으로 나눈 단어가 모두 들어 있으면 순서와 관계없이 맞음이다")
  void 단어가_모두_있으면_순서와_관계없이_맞음이다() {
    fixture.insert("P1", "보안 강화 AI 도입", "2026-12-01 09:00:00");

    RecommendedPreSpecResult result = read(conditions(List.of("AI 보안"), List.of()));

    assertThat(item(result, "P1").getMatchFlags()).isEqualTo("1");
  }

  // 케이스 3
  @Test
  @DisplayName("케이스3: 관심 키워드가 1개여도 SQL 오류 없이 한 자리 글자가 나온다")
  void 키워드_하나여도_한_자리_글자가_나온다() {
    fixture.insert("P1", "AI 학습", "2026-12-01 09:00:00");

    RecommendedPreSpecResult result = read(conditions(List.of("AI"), List.of()));

    assertThat(item(result, "P1").getMatchFlags()).isEqualTo("1");
  }

  // 케이스 4
  @Test
  @DisplayName("케이스4: 관심 키워드가 없으면 모든 행의 matchFlags는 빈 문자열이다")
  void 관심_키워드가_없으면_맞음_글자는_빈_문자열이다() {
    fixture.insert("P1", "AI 학습", "2026-12-01 09:00:00");
    fixture.insert("P2", "청사 청소", "2026-12-01 09:00:00");

    RecommendedPreSpecResult result = read(conditions(List.of(), List.of("청소")));

    assertThat(result.items()).hasSize(1);
    assertThat(item(result, "P1").getMatchFlags()).isEqualTo("");
  }

  // 케이스 5
  @Test
  @DisplayName("케이스5: 결과 순서는 맞음 글자의 1 개수가 많은 순이다")
  void 결과_순서는_맞음_글자_1_개수_내림차순이다() {
    fixture.insert("P1", "AI 보안 관제", "2026-12-01 09:00:00");
    fixture.insert("P2", "AI 플랫폼", "2026-12-02 09:00:00");
    fixture.insert("P3", "보안 점검", "2026-12-03 08:00:00");

    RecommendedPreSpecResult result = read(conditions(List.of("AI", "보안"), List.of()));

    List<Long> ones =
        result.items().stream()
            .map(i -> ((ScoredPreSpec) i).getMatchFlags())
            .map(f -> f.chars().filter(c -> c == '1').count())
            .toList();
    assertThat(ones).containsExactly(2L, 1L, 1L);
    assertThat(result.items().get(0).getPreSpecNo()).isEqualTo("P1");
  }

  // 케이스 6
  @Test
  @DisplayName("케이스6: 관심 키워드 20개면 matchFlags는 20자리이고 맞은 자리만 1이다")
  void 키워드_20개면_맞음_글자는_20자리다() {
    List<String> keywords = new ArrayList<>();
    for (int i = 1; i <= 20; i++) {
      keywords.add("키워드" + (char) ('가' + i));
    }
    fixture.insert("P1", keywords.get(0) + " " + keywords.get(19), "2026-12-01 09:00:00");

    RecommendedPreSpecResult result = read(conditions(keywords, List.of()));

    String expected = "1" + "0".repeat(18) + "1";
    assertThat(item(result, "P1").getMatchFlags()).isEqualTo(expected);
  }
}
