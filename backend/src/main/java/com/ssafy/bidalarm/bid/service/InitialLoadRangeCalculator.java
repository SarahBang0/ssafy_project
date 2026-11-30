package com.ssafy.bidalarm.bid.service;

import java.time.Clock;
import java.util.List;

/** 최초 적재 구간 계산 (FR-DATA-03.1). 최근 3개월을 한 달 단위 3구간으로 나눈다. */
public class InitialLoadRangeCalculator {

  private final Clock clock;

  public InitialLoadRangeCalculator(Clock clock) {
    this.clock = clock;
  }

  /** 오래된 순 3구간. */
  public List<CollectRange> calculate() {
    throw new UnsupportedOperationException("FR-DATA-03.1 미구현");
  }
}
