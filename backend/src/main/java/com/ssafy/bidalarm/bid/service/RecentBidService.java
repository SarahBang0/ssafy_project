package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.dto.RecentBidListResponse;
import com.ssafy.bidalarm.bid.mapper.RecentBidMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 최근 본 공고 기록. FR-BID-08.1 */
@Service
public class RecentBidService {

  private static final int KEEP = 3;

  private final BidNoticeFinder bidNoticeFinder;
  private final RecentBidMapper recentBidMapper;
  private final Clock clock;

  public RecentBidService(
      BidNoticeFinder bidNoticeFinder, RecentBidMapper recentBidMapper, Clock clock) {
    this.bidNoticeFinder = bidNoticeFinder;
    this.recentBidMapper = recentBidMapper;
    this.clock = clock;
  }

  @Transactional
  public void record(long memberId, String bidNo) {
    String cleanedBidNo = bidNoticeFinder.find(bidNo).getBidNo();
    LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    try {
      recentBidMapper.insert(memberId, cleanedBidNo, now);
    } catch (DuplicateKeyException e) {
      recentBidMapper.updateViewedAt(memberId, cleanedBidNo, now);
    }
    recentBidMapper.deleteOverLimit(memberId, KEEP);
  }

  /** 최근 본 공고 목록 (최근 3개). FR-BID-08.2 */
  public RecentBidListResponse list(AuthMember member) {
    throw new UnsupportedOperationException("FR-BID-08.2 미구현");
  }
}
