package com.ssafy.bidalarm.match.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.match.domain.ScoredBidNotice;
import com.ssafy.bidalarm.match.dto.RecommendedBidResult;
import com.ssafy.bidalarm.match.service.RecommendedBidReader;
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

/** FR-MATCH-02.1 맞춤 공고 SQL: 키워드별 맞음 글자(matchFlags) · 맞은 분류(matchedCategory). */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class RecommendedBidReaderMatchedTest {

  private static final Clock KST =
      Clock.fixed(Instant.parse("2026-12-03T01:00:00Z"), ZoneId.of("Asia/Seoul"));

  @Autowired RecommendedBidMapper mapper;
  @Autowired DataSource dataSource;

  MatchBidFixture fixture;

  @BeforeEach
  void setUp() {
    fixture = new MatchBidFixture(dataSource);
    fixture.clear();
  }

  private RecommendedBidResult read(CompanyConditions conditions) {
    return new RecommendedBidReader(KST, mapper).read(conditions, 1, 100);
  }

  private CompanyConditions conditions(
      List<String> include, List<String> exclude, List<String> categories) {
    return new CompanyConditions(include, exclude, null, null, categories, false);
  }

  private ScoredBidNotice item(RecommendedBidResult result, String bidNo) {
    return result.items().stream()
        .filter(i -> i.getBidNo().equals(bidNo))
        .findFirst()
        .orElseThrow();
  }

  // 케이스 1
  @Test
  @DisplayName("케이스1: 관심 키워드별로 맞으면 1, 아니면 0인 글자가 키워드 순서대로 나온다")
  void 키워드별_맞음_글자가_키워드_순서대로_나온다() {
    fixture.insert("B1", "000", "ACTIVE", "AI 클라우드 구축", null);
    fixture.insert("B2", "000", "ACTIVE", "AI 학습", null);
    fixture.insert("B3", "000", "ACTIVE", "클라우드 이전", null);

    RecommendedBidResult result = read(conditions(List.of("AI", "클라우드"), List.of(), List.of()));

    assertThat(item(result, "B1").getMatchFlags()).isEqualTo("11");
    assertThat(item(result, "B2").getMatchFlags()).isEqualTo("10");
    assertThat(item(result, "B3").getMatchFlags()).isEqualTo("01");
  }

  // 케이스 2
  @Test
  @DisplayName("케이스2: 관심 키워드가 1개여도 SQL 오류 없이 한 자리 글자가 나오고, 대소문자는 무시한다")
  void 키워드_하나여도_한_자리_글자가_나온다() {
    fixture.insert("B1", "000", "ACTIVE", "AI 학습", null);
    fixture.insert("B2", "000", "ACTIVE", "AI ai 분석", null);

    RecommendedBidResult result = read(conditions(List.of("AI"), List.of(), List.of()));

    assertThat(item(result, "B1").getMatchFlags()).isEqualTo("1");
    assertThat(item(result, "B2").getMatchFlags()).isEqualTo("1");
  }

  // 케이스 3
  @Test
  @DisplayName("케이스3: 공백으로 나눈 단어가 모두 들어 있으면 순서와 관계없이 맞음이다")
  void 단어가_모두_있으면_순서와_관계없이_맞음이다() {
    fixture.insert("B1", "000", "ACTIVE", "보안 강화 AI 도입", null);

    RecommendedBidResult result = read(conditions(List.of("AI 보안"), List.of(), List.of()));

    assertThat(item(result, "B1").getMatchFlags()).isEqualTo("1");
  }

  // 케이스 4
  @Test
  @DisplayName("케이스4: 중분류가 관심 분류와 같은 공고만 matchedCategory가 채워진다")
  void 분류가_맞은_공고만_맞은_분류가_채워진다() {
    fixture.insertWithCategory("B1", "공고 하나", null, "소프트웨어개발");
    fixture.insertWithCategory("B2", "공고 둘", null, "SOFTWARE");
    fixture.insertWithCategory("B3", "클라우드 구축", null, null);

    RecommendedBidResult result = read(conditions(List.of("클라우드"), List.of(), List.of("소프트웨어개발")));

    assertThat(item(result, "B1").getMatchedCategory()).isEqualTo("소프트웨어개발");
    assertThat(item(result, "B3").getMatchedCategory()).isNull();
  }

  // 케이스 4 (다른 분류)
  @Test
  @DisplayName("케이스4: 관심 분류와 다른 중분류로 키워드만 맞은 공고의 matchedCategory는 null이다")
  void 다른_분류_공고의_맞은_분류는_null이다() {
    fixture.insertWithCategory("B1", "클라우드 구축", null, "SOFTWARE");

    RecommendedBidResult result = read(conditions(List.of("클라우드"), List.of(), List.of("소프트웨어개발")));

    assertThat(item(result, "B1").getMatchedCategory()).isNull();
  }

  // 케이스 5
  @Test
  @DisplayName("케이스5: 분류는 대소문자를 무시하고 맞은 분류는 공고에 적힌 글자 그대로 나온다")
  void 분류_대소문자는_무시하고_공고_글자_그대로_나온다() {
    fixture.insertWithCategory("B1", "공고 하나", null, "Software");

    RecommendedBidResult result = read(conditions(List.of(), List.of(), List.of("software")));

    assertThat(item(result, "B1").getMatchedCategory()).isEqualTo("Software");
  }

  // 케이스 6
  @Test
  @DisplayName("케이스6: 모든 행에서 맞음 글자의 1 개수 + 맞은 분류 유무가 score와 같다")
  void 맞음_글자와_맞은_분류의_합이_점수와_같다() {
    fixture.insertWithCategory("B1", "AI 클라우드 구축", null, "소프트웨어개발");
    fixture.insertWithCategory("B2", "AI 학습", null, "소프트웨어개발");
    fixture.insertWithCategory("B3", "클라우드 이전", null, "기타");
    fixture.insertWithCategory("B4", "청사 청소", null, "소프트웨어개발");

    RecommendedBidResult result =
        read(conditions(List.of("AI", "클라우드"), List.of(), List.of("소프트웨어개발")));

    assertThat(result.items()).isNotEmpty();
    for (ScoredBidNotice i : result.items()) {
      long ones = i.getMatchFlags().chars().filter(c -> c == '1').count();
      long categoryPoint = i.getMatchedCategory() != null ? 1 : 0;
      assertThat(ones + categoryPoint).isEqualTo(i.getScore());
    }
  }

  // 케이스 7
  @Test
  @DisplayName("케이스7: 관심 키워드·분류가 없으면 matchFlags는 빈 문자열, matchedCategory는 null, 점수 0이다")
  void 관심_키워드와_분류가_없으면_글자는_비고_분류는_null이다() {
    fixture.insert("B1", "000", "ACTIVE", "AI 학습", null);
    fixture.insert("B2", "000", "ACTIVE", "청사 청소", null);

    RecommendedBidResult result = read(conditions(List.of(), List.of("청소"), List.of()));

    assertThat(result.items()).hasSize(1);
    ScoredBidNotice only = item(result, "B1");
    assertThat(only.getMatchFlags()).isEqualTo("");
    assertThat(only.getMatchedCategory()).isNull();
    assertThat(only.getScore()).isZero();
  }

  // 케이스 8
  @Test
  @DisplayName("케이스8: 관심 분류만 저장하면 matchFlags는 빈 문자열이다")
  void 분류만_저장하면_맞음_글자는_빈_문자열이다() {
    fixture.insertWithCategory("B1", "공고 하나", null, "소프트웨어개발");

    RecommendedBidResult result = read(conditions(List.of(), List.of(), List.of("소프트웨어개발")));

    assertThat(item(result, "B1").getMatchFlags()).isEqualTo("");
  }

  // 케이스 8
  @Test
  @DisplayName("케이스8: 관심 키워드만 저장하면 matchedCategory는 null이다")
  void 키워드만_저장하면_맞은_분류는_null이다() {
    fixture.insertWithCategory("B1", "AI 학습", null, "소프트웨어개발");

    RecommendedBidResult result = read(conditions(List.of("AI"), List.of(), List.of()));

    assertThat(item(result, "B1").getMatchedCategory()).isNull();
  }

  // 케이스 9
  @Test
  @DisplayName("케이스9: 관심 키워드 20개면 matchFlags는 20자리이고 맞은 자리만 1이다")
  void 키워드_20개면_맞음_글자는_20자리다() {
    List<String> keywords = new ArrayList<>();
    for (int i = 1; i <= 20; i++) {
      keywords.add("키워드" + (char) ('가' + i));
    }
    fixture.insert("B1", "000", "ACTIVE", keywords.get(0) + " " + keywords.get(19), null);

    RecommendedBidResult result = read(conditions(keywords, List.of(), List.of()));

    String expected = "1" + "0".repeat(18) + "1";
    assertThat(item(result, "B1").getMatchFlags()).isEqualTo(expected);
  }
}
