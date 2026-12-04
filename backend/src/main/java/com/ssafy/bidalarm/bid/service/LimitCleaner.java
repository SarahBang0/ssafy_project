package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.CleanedLimits;

/** 받은 지역·면허 제한을 용역만 골라 저장 칸 값으로 조립한다 (FR-DATA-07.3). */
public class LimitCleaner {

  public LimitCleaner() {}

  public CleanedLimits clean(CollectedLimits collected) {
    throw new UnsupportedOperationException("FR-DATA-07.3 미구현");
  }
}
