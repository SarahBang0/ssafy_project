package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.dto.BidSummaryResponse;
import com.ssafy.bidalarm.bid.mapper.BidSummaryMapper;
import org.springframework.stereotype.Service;

/** 저장된 3줄 요약 조회. FR-AI-02.5 */
@Service
public class BidSummaryReadService {

  private final BidNoticeFinder finder;
  private final BidSummaryMapper mapper;

  public BidSummaryReadService(BidNoticeFinder finder, BidSummaryMapper mapper) {
    this.finder = finder;
    this.mapper = mapper;
  }

  public BidSummaryResponse get(String bidNo) {
    throw new UnsupportedOperationException("FR-AI-02.5 미구현");
  }
}
