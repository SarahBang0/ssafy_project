package com.ssafy.bidalarm.bid.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

public class CollectRangeCalculator {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final long OVERLAP_MINUTES = 30;
  private static final long MAX_DAYS = 31;

  private final Clock clock;

  public CollectRangeCalculator(Clock clock) {
    this.clock = clock;
  }

  public CollectRange calculate(Optional<LocalDateTime> lastSuccessEnd) {
    if (lastSuccessEnd.isEmpty()) {
      return CollectRange.skip(CollectRange.SkipReason.NO_HISTORY);
    }
    LocalDateTime start = lastSuccessEnd.get().minusMinutes(OVERLAP_MINUTES);
    LocalDateTime end = LocalDateTime.now(clock.withZone(KST)).truncatedTo(ChronoUnit.MINUTES);
    if (!start.isBefore(end)) {
      return CollectRange.skip(CollectRange.SkipReason.EMPTY_RANGE);
    }
    LocalDateTime maxEnd = start.plusDays(MAX_DAYS);
    if (end.isAfter(maxEnd)) {
      end = maxEnd;
    }
    return CollectRange.of(start, end);
  }
}
