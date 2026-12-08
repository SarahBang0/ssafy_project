package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.mapper.BidSummaryMapper;
import java.time.Clock;

/** 3줄 요약 만들기 한 회차. FR-AI-02.4 (껍데기) */
public class BidSummaryRound {

  public BidSummaryRound(
      BidSummaryMapper mapper, BidSummaryService service, Clock clock, int batchSize) {}

  public void runOnce() {
    throw new UnsupportedOperationException("FR-AI-02.4 미구현");
  }
}
