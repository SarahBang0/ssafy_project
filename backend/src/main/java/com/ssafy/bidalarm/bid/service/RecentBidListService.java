package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidStatus;
import com.ssafy.bidalarm.bid.dto.BidSummary;
import com.ssafy.bidalarm.bid.dto.RecentBidItem;
import com.ssafy.bidalarm.bid.dto.RecentBidListResponse;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.bid.mapper.RecentBidMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;

/** 최근 본 공고 목록 (최근 3개). FR-BID-08.2 */
@Service
public class RecentBidListService {

  private static final int KEEP = 3;
  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  private final RecentBidMapper recentBidMapper;
  private final WatchMapper watchMapper;
  private final CollectLogMapper collectLogMapper;
  private final Clock clock;

  public RecentBidListService(
      RecentBidMapper recentBidMapper,
      WatchMapper watchMapper,
      CollectLogMapper collectLogMapper,
      Clock clock) {
    this.recentBidMapper = recentBidMapper;
    this.watchMapper = watchMapper;
    this.collectLogMapper = collectLogMapper;
    this.clock = clock;
  }

  public RecentBidListResponse list(AuthMember member) {
    // 요청당 한 번만 읽어 모든 항목에 같은 now를 쓴다. 서버 시계가 UTC여도 KST
    LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), KST);
    List<BidNotice> notices = recentBidMapper.findRecentNotices(member.memberId(), KEEP);
    Set<String> watched = Set.of();
    if (!notices.isEmpty()) {
      List<String> bidNos = notices.stream().map(BidNotice::getBidNo).distinct().toList();
      watched = Set.copyOf(watchMapper.findWatchedBidNos(member.companyId(), bidNos));
    }
    Set<String> watchedNos = watched;
    List<RecentBidItem> items =
        notices.stream()
            .map(
                n -> {
                  BidSummary card =
                      BidSummary.from(n).withWatched(watchedNos.contains(n.getBidNo()));
                  return new RecentBidItem(
                      card,
                      card.closeAt() != null && card.closeAt().isBefore(now),
                      n.getStatus() == BidStatus.CANCELED);
                })
            .toList();
    return new RecentBidListResponse(items, collectLogMapper.findLastBidSuccessEnd().orElse(null));
  }
}
