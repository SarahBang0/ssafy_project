package com.ssafy.bidalarm.bid.domain;

import java.time.LocalDateTime;

/** 정제를 마친 지역 제한 한 행 (FR-DATA-07.3). */
public record CleanedRegionLimit(
    String bidNo, String bidOrd, Integer limitNo, String regionName, LocalDateTime registeredAt) {

  public boolean hasRequired() {
    throw new UnsupportedOperationException("FR-DATA-07.3 미구현");
  }
}
