package com.ssafy.bidalarm.match.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.company.service.CompanyConditionService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.match.domain.ScoredBidNotice;
import com.ssafy.bidalarm.match.dto.RecommendedBidResponse;
import com.ssafy.bidalarm.match.dto.RecommendedBidResult;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

/** FR-MATCH-01.9 서비스가 sort를 Reader에 넘긴다. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RecommendedBidServiceSortTest {

  private static final AuthMember MEMBER = new AuthMember(1L, 10L, "REPRESENTATIVE");
  private static final CompanyConditions AI_CONDITIONS =
      new CompanyConditions(List.of("AI"), List.of(), null, null, List.of(), false);
  private static final CompanyConditions EMPTY_CONDITIONS =
      new CompanyConditions(List.of(), List.of(), null, null, List.of(), false);

  @Mock CompanyConditionService companyConditionService;
  @Mock RecommendedBidReader recommendedBidReader;
  @Mock CollectLogMapper collectLogMapper;

  @InjectMocks RecommendedBidService service;

  @BeforeEach
  void 기본값_수집_기록_없음() {
    given(collectLogMapper.findLastBidSuccessEnd()).willReturn(Optional.empty());
  }

  private ScoredBidNotice notice(String no) {
    ScoredBidNotice n = new ScoredBidNotice();
    ReflectionTestUtils.setField(n, "bidNo", no);
    ReflectionTestUtils.setField(n, "bidOrd", "000");
    ReflectionTestUtils.setField(n, "title", "제목-" + no);
    ReflectionTestUtils.setField(n, "closeAt", LocalDateTime.of(2026, 12, 10, 10, 0));
    n.setScore(1);
    return n;
  }

  // 케이스 10 ①
  @ParameterizedTest
  @EnumSource(
      value = RecommendedBidSort.class,
      names = {"CLOSE_AT", "PRICE"})
  void 조건이_있으면_받은_sort를_page_size와_함께_Reader에_넘기고_결과를_그대로_조립한다(RecommendedBidSort sort) {
    given(companyConditionService.getConditions(1L)).willReturn(AI_CONDITIONS);
    given(recommendedBidReader.read(AI_CONDITIONS, sort, 2, 10))
        .willReturn(new RecommendedBidResult(25, 0, List.of(notice("A"), notice("B"))));

    RecommendedBidResponse res = service.recommend(MEMBER, sort, 2, 10);

    verify(recommendedBidReader).read(AI_CONDITIONS, sort, 2, 10);
    assertThat(res.items()).hasSize(2);
    assertThat(res.items().get(0).bidNoticeNo()).isEqualTo("A");
    assertThat(res.items().get(1).bidNoticeNo()).isEqualTo("B");
    assertThat(res.totalCount()).isEqualTo(25);
    assertThat(res.page()).isEqualTo(2);
    assertThat(res.size()).isEqualTo(10);
  }

  // 케이스 10 ②
  @ParameterizedTest
  @EnumSource(
      value = RecommendedBidSort.class,
      names = {"CLOSE_AT", "PRICE"})
  void 조건이_모두_비면_sort와_관계없이_빈_목록이고_Reader를_부르지_않는다(RecommendedBidSort sort) {
    given(companyConditionService.getConditions(1L)).willReturn(EMPTY_CONDITIONS);

    RecommendedBidResponse res = service.recommend(MEMBER, sort, 1, 20);

    assertThat(res.items()).isEmpty();
    assertThat(res.totalCount()).isZero();
    verifyNoInteractions(recommendedBidReader);
  }
}
