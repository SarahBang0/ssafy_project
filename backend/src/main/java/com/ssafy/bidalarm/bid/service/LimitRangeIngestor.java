package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.CleanedLimits;
import com.ssafy.bidalarm.global.collect.CollectTally;
import org.springframework.stereotype.Service;

/** 구간 하나 받기 → 정제 → 저장 (FR-DATA-07.5). 지역·면허를 모두 받은 뒤에 저장한다. */
@Service
public class LimitRangeIngestor {

  private final LimitListCollector collector;
  private final LimitCleaner cleaner;
  private final LimitSaver saver;

  public LimitRangeIngestor(LimitListCollector collector, LimitCleaner cleaner, LimitSaver saver) {
    this.collector = collector;
    this.cleaner = cleaner;
    this.saver = saver;
  }

  public LimitSaveResult ingest(CollectRange range, CollectTally tally) {
    CollectedLimits collected =
        collector.collect(range.startParam(), range.endParam(), tally.retryCounter());
    CleanedLimits cleaned = cleaner.clean(collected);
    LimitSaveResult result = saver.save(cleaned);
    tally.add(result.inserted(), result.updated(), result.skipped());
    return result;
  }
}
