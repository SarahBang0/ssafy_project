package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.mapper.RecentBidMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

/** FR-BID-08.1 같은 공고 동시 기록: 넣다가 유일 키에 걸리면 시각 갱신으로 처리한다. */
class RecentBidServiceTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String BID = "R26BK01736987";

  private final BidNoticeFinder finder = mock(BidNoticeFinder.class);
  private final RecentBidMapper mapper = mock(RecentBidMapper.class);
  private final Clock clock = Clock.fixed(Instant.parse("2026-12-21T01:00:00.789Z"), KST);
  private final RecentBidService service = new RecentBidService(finder, mapper, clock);

  // 12
  @Test
  void 넣다가_중복_키_예외가_나면_잡아서_시각을_갱신하고_정상_반환한다() {
    // Given 확인한 뒤 넣기 직전에 다른 요청이 같은 줄을 넣은 상황
    BidNotice notice = mock(BidNotice.class);
    when(notice.getBidNo()).thenReturn(BID);
    when(finder.find(BID)).thenReturn(notice);
    when(mapper.insert(anyLong(), eq(BID), any(LocalDateTime.class)))
        .thenThrow(new DuplicateKeyException("uk_recent_bid_member_bid"));

    // When / Then
    assertThatCode(() -> service.record(1L, BID)).doesNotThrowAnyException();
    verify(mapper).updateViewedAt(1L, BID, LocalDateTime.of(2026, 12, 21, 10, 0, 0));
  }
}
