package com.ssafy.bidalarm.bid.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** 최초 적재 구간 계산 (FR-DATA-03.1). 최근 3개월을 한 달 단위 3구간으로 나눈다. */
public class InitialLoadRangeCalculator {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  private final Clock clock;

  public InitialLoadRangeCalculator(Clock clock) {
    this.clock = clock;
  }

  /** 오래된 순 3구간. */
  public List<CollectRange> calculate() {
    LocalDateTime end = LocalDateTime.now(clock.withZone(KST)).truncatedTo(ChronoUnit.MINUTES);
    LocalDateTime b0 = end.minusMonths(3);
    LocalDateTime b1 = end.minusMonths(2);
    LocalDateTime b2 = end.minusMonths(1);
    return List.of(CollectRange.of(b0, b1), CollectRange.of(b1, b2), CollectRange.of(b2, end));
  }
}
