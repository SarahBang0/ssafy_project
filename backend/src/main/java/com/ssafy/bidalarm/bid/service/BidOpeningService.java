package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.dto.BidOpeningResponse;
import com.ssafy.bidalarm.global.client.G2bAwardClient;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** 개찰 결과 조회 (FR-BID-07.4). */
@Service
@RequiredArgsConstructor
public class BidOpeningService {

  private final BidNoticeFinder noticeFinder;
  private final BidOpeningStore store;
  private final G2bAwardClient g2bAwardClient;
  private final Clock clock;

  public BidOpeningResponse get(String bidNo) {
    throw new UnsupportedOperationException("FR-BID-07.4 미구현");
  }
}
