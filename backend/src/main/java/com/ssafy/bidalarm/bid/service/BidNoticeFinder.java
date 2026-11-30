package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.mapper.BidNoticeMapper;
import org.springframework.stereotype.Service;

/** 공고 상세 조회 (입력 정리·404). FR-BID-03.1 */
@Service
public class BidNoticeFinder {

  private final BidNoticeMapper mapper;

  public BidNoticeFinder(BidNoticeMapper mapper) {
    this.mapper = mapper;
  }

  public BidNotice find(String bidNo) {
    throw new UnsupportedOperationException("FR-BID-03.1 미구현");
  }
}
