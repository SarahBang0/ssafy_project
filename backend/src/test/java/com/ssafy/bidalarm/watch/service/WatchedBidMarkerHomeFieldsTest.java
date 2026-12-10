package com.ssafy.bidalarm.watch.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.ssafy.bidalarm.bid.dto.BidSummary;
import com.ssafy.bidalarm.bid.dto.HomeFieldResponse;
import com.ssafy.bidalarm.bid.dto.HomeResponse;
import com.ssafy.bidalarm.bid.dto.HomeSectionResponse;
import com.ssafy.bidalarm.bid.dto.HomeTodayResponse;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/** BUG-1348 홈 분야 카드 안 공고의 찜 표시. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WatchedBidMarkerHomeFieldsTest {

  private static final AuthMember MEMBER = new AuthMember(1L, 10L, "REPRESENTATIVE");

  @Mock WatchMapper watchMapper;

  private static BidSummary card(String no) {
    return new BidSummary(no, "000", "제목-" + no, "기관", 1000L, 2000L, null, "일반", false, false);
  }

  @Test
  void 분야_카드_안_찜한_공고만_watched가_true이고_찜_조회는_한_번이다() {
    given(watchMapper.findWatchedBidNos(anyLong(), any())).willReturn(List.of("F1"));
    HomeResponse home =
        new HomeResponse(
            null,
            new HomeSectionResponse(1, List.of(card("C1"))),
            new HomeTodayResponse(
                1,
                List.of(card("T1")),
                List.of(new HomeFieldResponse("토목공사", 2, List.of(card("F1"), card("F2"))))));

    HomeResponse result = new WatchedBidMarker(watchMapper).mark(MEMBER, home);

    List<BidSummary> fieldItems = result.today().fields().get(0).items();
    assertThat(fieldItems.get(0).watched()).isTrue();
    assertThat(fieldItems.get(1).watched()).isFalse();
    verify(watchMapper, times(1)).findWatchedBidNos(anyLong(), any());
  }
}
