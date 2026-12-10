package com.ssafy.bidalarm.match.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.company.service.CompanyConditionService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.match.domain.ScoredBidNotice;
import com.ssafy.bidalarm.match.dto.RecommendedBidResponse;
import com.ssafy.bidalarm.match.dto.RecommendedBidResult;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import com.ssafy.bidalarm.watch.service.WatchedBidMarker;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

/** FR-MATCH-02.2 맞춤 공고 응답의 matchedKeywords · matchedCategory */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RecommendedBidServiceMatchedTest {

  private static final AuthMember MEMBER = new AuthMember(1L, 10L, "REPRESENTATIVE");

  @Mock CompanyConditionService companyConditionService;
  @Mock RecommendedBidReader recommendedBidReader;
  @Mock CollectLogMapper collectLogMapper;
  @Mock WatchMapper watchMapper;

  @InjectMocks RecommendedBidService service;

  @BeforeEach
  void 기준시각_없음() {
    given(collectLogMapper.findLastBidSuccessEnd()).willReturn(Optional.empty());
  }

  private static CompanyConditions 조건(List<String> include, List<String> exclude) {
    return new CompanyConditions(include, exclude, null, null, List.of(), false);
  }

  private static ScoredBidNotice 공고(String no, String flags, String category) {
    ScoredBidNotice n = new ScoredBidNotice();
    ReflectionTestUtils.setField(n, "bidNo", no);
    ReflectionTestUtils.setField(n, "bidOrd", "000");
    ReflectionTestUtils.setField(n, "title", "제목-" + no);
    n.setMatchFlags(flags);
    n.setMatchedCategory(category);
    return n;
  }

  private void 준비(CompanyConditions conditions, ScoredBidNotice... notices) {
    given(companyConditionService.getConditions(1L)).willReturn(conditions);
    given(recommendedBidReader.read(any(), anyInt(), anyInt()))
        .willReturn(new RecommendedBidResult(notices.length, 0, List.of(notices)));
  }

  @Test
  @DisplayName("1. matchFlags가 1인 자리의 관심 키워드가 저장 글자·순서대로 나온다")
  void 켜진_자리의_키워드가_matchedKeywords가_된다() {
    준비(조건(List.of("AI", "클라우드", "Ai보안"), List.of()), 공고("A", "101", null));

    RecommendedBidResponse res = service.recommend(MEMBER, 1, 20);

    assertThat(res.items().get(0).matchedKeywords()).containsExactly("AI", "Ai보안");
  }

  @ParameterizedTest
  @CsvSource(
      value = {"''", "NULL"},
      nullValues = "NULL")
  @DisplayName("2. matchFlags가 빈 문자열이거나 null이면 matchedKeywords는 빈 배열이다")
  void 플래그가_없으면_빈_목록이다(String flags) {
    준비(조건(List.of("AI", "보안"), List.of()), 공고("A", flags, null));

    RecommendedBidResponse res = service.recommend(MEMBER, 1, 20);

    assertThat(res.items().get(0).matchedKeywords()).isEmpty();
  }

  @ParameterizedTest
  @CsvSource({"'첫 키워드,둘째,셋째', 1, 첫 키워드", "'그 키워드', 11, 그 키워드"})
  @DisplayName("3. matchFlags 길이가 키워드 수와 달라도 예외 없이 있는 자리까지만 짝짓는다")
  void 길이가_달라도_예외없이_짝짓는다(String keywords, String flags, String expected) {
    준비(조건(List.of(keywords.split(",")), List.of()), 공고("A", flags, null));

    RecommendedBidResponse res = service.recommend(MEMBER, 1, 20);

    assertThat(res.items().get(0).matchedKeywords()).containsExactly(expected);
  }

  @Test
  @DisplayName("4. 공고마다 자기 matchFlags·분류로 각각 채워진다")
  void 공고마다_각자의_근거가_채워진다() {
    준비(조건(List.of("AI"), List.of()), 공고("A", "", "소프트웨어개발"), 공고("B", "1", null));

    RecommendedBidResponse res = service.recommend(MEMBER, 1, 20);

    assertThat(res.items().get(0).matchedKeywords()).isEmpty();
    assertThat(res.items().get(0).matchedCategory()).isEqualTo("소프트웨어개발");
    assertThat(res.items().get(1).matchedKeywords()).containsExactly("AI");
    assertThat(res.items().get(1).matchedCategory()).isNull();
  }

  @Test
  @DisplayName("5. 관심 키워드·분류가 없으면 빈 배열과 null이다")
  void 관심_키워드_분류가_없으면_빈_목록과_null이다() {
    준비(조건(List.of(), List.of("제외")), 공고("A", null, null));

    RecommendedBidResponse res = service.recommend(MEMBER, 1, 20);

    assertThat(res.items().get(0).matchedKeywords()).isEmpty();
    assertThat(res.items().get(0).matchedCategory()).isNull();
  }

  @Test
  @DisplayName("6. 공백뿐인 키워드는 SQL과 같이 빼고 남은 목록으로 짝짓는다")
  void 공백뿐인_키워드를_뺀_목록으로_짝짓는다() {
    준비(조건(List.of("AI", "  ", "보안"), List.of()), 공고("A", "11", null));

    RecommendedBidResponse res = service.recommend(MEMBER, 1, 20);

    assertThat(res.items().get(0).matchedKeywords()).containsExactly("AI", "보안");
  }

  @Test
  @DisplayName("7. 찜 표시를 거쳐도 matchedKeywords·matchedCategory가 유지된다")
  void 찜_표시를_거쳐도_근거가_유지된다() {
    준비(조건(List.of("AI"), List.of()), 공고("A", "1", "소프트웨어개발"));
    given(watchMapper.findWatchedBidNos(10L, List.of("A"))).willReturn(List.of("A"));

    RecommendedBidResponse res =
        new WatchedBidMarker(watchMapper).mark(MEMBER, service.recommend(MEMBER, 1, 20));

    assertThat(res.items().get(0).watched()).isTrue();
    assertThat(res.items().get(0).matchedKeywords()).containsExactly("AI");
    assertThat(res.items().get(0).matchedCategory()).isEqualTo("소프트웨어개발");
  }
}
