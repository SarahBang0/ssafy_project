package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidChange;
import com.ssafy.bidalarm.bid.domain.BidChangeSource;
import java.util.List;

/** 앞뒤 두 차수를 비교해 달라진 항목만 돌려준다 (FR-DATA-06.1). */
public class BidChangeCalculator {

  public List<BidChange> calculate(BidChangeSource before, BidChangeSource after) {
    throw new UnsupportedOperationException("FR-DATA-06.1 미구현");
  }
}
