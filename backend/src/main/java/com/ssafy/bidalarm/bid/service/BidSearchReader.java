package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.mapper.BidSearchMapper;
import java.time.Clock;
import org.springframework.stereotype.Service;

/** 공고 목록 검색. FR-BID-02.1 */
@Service
public class BidSearchReader {

  private final Clock clock;
  private final BidSearchMapper mapper;

  public BidSearchReader(Clock clock, BidSearchMapper mapper) {
    this.clock = clock;
    this.mapper = mapper;
  }

  public BidSearchResult read(BidSearchCondition condition) {
    throw new UnsupportedOperationException("FR-BID-02.1 미구현");
  }
}
