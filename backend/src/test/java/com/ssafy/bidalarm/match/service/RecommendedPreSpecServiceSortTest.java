package com.ssafy.bidalarm.match.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.company.service.CompanyConditionService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.match.dto.RecommendedPreSpecResponse;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/** FR-MATCH-01.28 서비스 sort와 빈 조건. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RecommendedPreSpecServiceSortTest {

  private static final AuthMember MEMBER = new AuthMember(1L, 10L, "REPRESENTATIVE");
  private static final CompanyConditions EMPTY_CONDITIONS =
      new CompanyConditions(List.of(), List.of(), null, null, List.of(), false);
  private static final LocalDateTime PRE_SPEC_END = LocalDateTime.of(2026, 12, 3, 9, 0);

  @Mock CompanyConditionService companyConditionService;
  @Mock RecommendedPreSpecReader recommendedPreSpecReader;
  @Mock CollectLogMapper collectLogMapper;
  @Mock WatchMapper watchMapper;

  @InjectMocks RecommendedPreSpecService service;

  // 케이스 9
  @Test
  void 조건이_모두_비면_LATEST여도_빈_응답이고_Reader를_부르지_않는다() {
    given(companyConditionService.getConditions(1L)).willReturn(EMPTY_CONDITIONS);
    given(collectLogMapper.findLastPreSpecSuccessEnd()).willReturn(Optional.of(PRE_SPEC_END));

    RecommendedPreSpecResponse res =
        service.recommend(MEMBER, RecommendedPreSpecSort.LATEST, 1, 20);

    assertThat(res.items()).isEmpty();
    assertThat(res.totalCount()).isZero();
    assertThat(res.page()).isEqualTo(1);
    assertThat(res.size()).isEqualTo(20);
    assertThat(res.collectedAt()).isEqualTo(PRE_SPEC_END);
    verifyNoInteractions(recommendedPreSpecReader);
  }
}
