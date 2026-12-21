package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.mapper.RecentBidMapper;
import java.time.Clock;
import org.springframework.stereotype.Service;

/** 최근 본 공고 기록. FR-BID-08.1 */
@Service
public class RecentBidService {

  private final BidNoticeFinder bidNoticeFinder;
  private final RecentBidMapper recentBidMapper;
  private final Clock clock;

  public RecentBidService(
      BidNoticeFinder bidNoticeFinder, RecentBidMapper recentBidMapper, Clock clock) {
    this.bidNoticeFinder = bidNoticeFinder;
    this.recentBidMapper = recentBidMapper;
    this.clock = clock;
  }

  public void record(long memberId, String bidNo) {
    throw new UnsupportedOperationException("FR-BID-08.1 미구현");
  }
}
