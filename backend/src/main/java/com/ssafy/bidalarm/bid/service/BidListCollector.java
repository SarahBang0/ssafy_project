package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.global.client.G2bBidClient;

/** 한 구간(inqryBgnDt~inqryEndDt)의 공고 목록을 999건씩 끝 페이지까지 받는다. */
public class BidListCollector {

  public BidListCollector(G2bBidClient client) {}

  public CollectedBids collect(String inqryBgnDt, String inqryEndDt) {
    throw new UnsupportedOperationException("FR-DATA-01.3 미구현");
  }
}
