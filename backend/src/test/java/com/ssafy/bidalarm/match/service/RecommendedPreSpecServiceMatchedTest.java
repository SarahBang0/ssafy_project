package com.ssafy.bidalarm.match.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.company.service.CompanyConditionService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.match.domain.ScoredPreSpec;
import com.ssafy.bidalarm.match.dto.RecommendedPreSpecResponse;
import com.ssafy.bidalarm.match.dto.RecommendedPreSpecResult;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

/** FR-MATCH-02.4 맞춤 사전규격 응답의 matchedKeywords */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RecommendedPreSpecServiceMatchedTest {

  private static final AuthMember MEMBER = new AuthMember(1L, 10L, "REPRESENTATIVE");

  @Mock CompanyConditionService companyConditionService;
  @Mock RecommendedPreSpecReader recommendedPreSpecReader;
  @Mock CollectLogMapper collectLogMapper;
  @Mock WatchMapper watchMapper;

  @InjectMocks RecommendedPreSpecService service;

  @BeforeEach
  void 기준시각_없음_찜_없음() {
    given(collectLogMapper.findLastPreSpecSuccessEnd()).willReturn(Optional.empty());
    given(watchMapper.findWatchedPreSpecNos(anyLong(), anyCollection())).willReturn(List.of());
  }

  private static CompanyConditions 조건(List<String> include, Long budgetMin, Long budgetMax) {
    return new CompanyConditions(include, List.of(), budgetMin, budgetMax, List.of(), false);
  }

  private static ScoredPreSpec 사전규격(String no, String flags) {
    ScoredPreSpec p = new ScoredPreSpec();
    ReflectionTestUtils.setField(p, "preSpecNo", no);
    ReflectionTestUtils.setField(p, "title", "사업-" + no);
    p.setMatchFlags(flags);
    return p;
  }

  private void 준비(CompanyConditions conditions, ScoredPreSpec... items) {
    given(companyConditionService.getConditions(1L)).willReturn(conditions);
    given(recommendedPreSpecReader.read(any(), any(), anyInt(), anyInt()))
        .willReturn(new RecommendedPreSpecResult(items.length, List.of(items)));
  }

  @Test
  @DisplayName("1. matchFlags가 1인 자리의 관심 키워드가 matchedKeywords가 된다")
  void 켜진_자리의_키워드가_matchedKeywords가_된다() {
    준비(조건(List.of("AI", "보안"), null, null), 사전규격("A", "10"));

    RecommendedPreSpecResponse res = service.recommend(MEMBER, RecommendedPreSpecSort.SCORE, 1, 20);

    assertThat(res.items().get(0).matchedKeywords()).containsExactly("AI");
  }

  @Test
  @DisplayName("2. 공백뿐인 키워드는 빼고 남은 목록으로 짝짓는다")
  void 공백뿐인_키워드를_뺀_목록으로_짝짓는다() {
    준비(조건(List.of("AI", "  ", "보안"), null, null), 사전규격("A", "11"));

    RecommendedPreSpecResponse res = service.recommend(MEMBER, RecommendedPreSpecSort.SCORE, 1, 20);

    assertThat(res.items().get(0).matchedKeywords()).containsExactly("AI", "보안");
  }

  @Test
  @DisplayName("3. 관심 키워드가 없으면 matchedKeywords는 빈 배열이다")
  void 관심_키워드가_없으면_빈_목록이다() {
    준비(조건(List.of(), 1000L, null), 사전규격("A", ""));

    RecommendedPreSpecResponse res = service.recommend(MEMBER, RecommendedPreSpecSort.SCORE, 1, 20);

    assertThat(res.items().get(0).matchedKeywords()).isEmpty();
  }

  @Test
  @DisplayName("4. 찜한 사전규격은 watched와 matchedKeywords가 함께 맞는다")
  void 찜한_사전규격도_맞은_키워드가_함께_나온다() {
    준비(조건(List.of("AI", "보안"), null, null), 사전규격("A", "01"));
    given(watchMapper.findWatchedPreSpecNos(10L, List.of("A"))).willReturn(List.of("A"));

    RecommendedPreSpecResponse res = service.recommend(MEMBER, RecommendedPreSpecSort.SCORE, 1, 20);

    assertThat(res.items().get(0).watched()).isTrue();
    assertThat(res.items().get(0).matchedKeywords()).containsExactly("보안");
  }
}
