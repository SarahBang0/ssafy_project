package com.ssafy.bidalarm.watch.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.match.dto.RecommendedBidResponse;
import com.ssafy.bidalarm.match.dto.RecommendedBidSummary;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/** FR-MATCH-01.4 맞춤 목록 찜 표시 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WatchedBidMarkerRecommendedTest {

  private static final AuthMember MEMBER_1 = new AuthMember(1L, 10L, "REPRESENTATIVE");
  private static final AuthMember MEMBER_3 = new AuthMember(3L, 20L, "REPRESENTATIVE");
  private static final LocalDateTime COLLECTED_AT = LocalDateTime.of(2026, 12, 2, 8, 0);

  @Mock WatchMapper watchMapper;

  private RecommendedBidSummary card(String no, int score) {
    return new RecommendedBidSummary(
        no,
        "000",
        "제목-" + no,
        "기관",
        1000L,
        2000L,
        null,
        "일반",
        false,
        false,
        score,
        List.of(),
        null);
  }

  private RecommendedBidResponse response(List<RecommendedBidSummary> items) {
    return new RecommendedBidResponse(items, 2, 10, 25, 0, COLLECTED_AT);
  }

  @Test
  @DisplayName("8. 회사가 찜한 공고만 true가 되고 나머지 칸은 그대로다")
  void 찜한_공고만_watched가_true가_된다() {
    given(watchMapper.findWatchedBidNos(10L, List.of("A", "B"))).willReturn(List.of("A"));
    RecommendedBidResponse input = response(List.of(card("A", 2), card("B", 0)));

    RecommendedBidResponse res = new WatchedBidMarker(watchMapper).mark(MEMBER_1, input);

    verify(watchMapper, times(1)).findWatchedBidNos(10L, List.of("A", "B"));
    assertThat(res.items().get(0).watched()).isTrue();
    assertThat(res.items().get(1).watched()).isFalse();
    assertThat(res.items().get(0).score()).isEqualTo(2);
    assertThat(res.items().get(1).score()).isZero();
    assertThat(res.page()).isEqualTo(2);
    assertThat(res.size()).isEqualTo(10);
    assertThat(res.totalCount()).isEqualTo(25);
    assertThat(res.collectedAt()).isEqualTo(COLLECTED_AT);
  }

  @Test
  @DisplayName("9-1. 목록이 비면 찜을 조회하지 않고 그대로 돌려준다")
  void 빈_목록이면_조회_없이_그대로다() {
    RecommendedBidResponse input = response(List.of());

    RecommendedBidResponse res = new WatchedBidMarker(watchMapper).mark(MEMBER_1, input);

    assertThat(res).isEqualTo(input);
    verify(watchMapper, never()).findWatchedBidNos(anyLong(), any());
  }

  @Test
  @DisplayName("9-2. 다른 회사 회원은 자기 회사 id로 찜을 조회한다")
  void 다른_회사_회원은_자기_회사로_조회한다() {
    given(watchMapper.findWatchedBidNos(20L, List.of("A"))).willReturn(List.of());
    RecommendedBidResponse input = response(List.of(card("A", 1)));

    RecommendedBidResponse res = new WatchedBidMarker(watchMapper).mark(MEMBER_3, input);

    verify(watchMapper).findWatchedBidNos(20L, List.of("A"));
    assertThat(res.items().get(0).watched()).isFalse();
  }
}
