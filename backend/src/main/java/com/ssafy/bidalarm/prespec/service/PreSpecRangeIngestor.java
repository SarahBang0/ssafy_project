package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.bid.service.CollectRange;
import com.ssafy.bidalarm.global.collect.CollectTally;
import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import java.util.List;
import org.springframework.stereotype.Service;

/** 구간 하나 받기 → 정제 → 저장 (FR-DATA-09.5). */
@Service
public class PreSpecRangeIngestor {

  private final PreSpecListCollector collector;
  private final PreSpecCleaner cleaner;
  private final PreSpecSaver saver;

  public PreSpecRangeIngestor(
      PreSpecListCollector collector, PreSpecCleaner cleaner, PreSpecSaver saver) {
    this.collector = collector;
    this.cleaner = cleaner;
    this.saver = saver;
  }

  public PreSpecIngestResult ingest(CollectRange range) {
    return ingest(range, new CollectTally());
  }

  public PreSpecIngestResult ingest(CollectRange range, CollectTally tally) {
    CollectedPreSpecs collected =
        collector.collect(range.startParam(), range.endParam(), tally.retryCounter());
    List<CleanedPreSpec> cleaned = collected.items().stream().map(cleaner::clean).toList();
    PreSpecSaveResult saveResult = saver.save(cleaned);
    tally.add(saveResult.inserted(), saveResult.updated(), saveResult.skipped());
    return new PreSpecIngestResult(
        collected.callCount(),
        saveResult.saved(),
        saveResult.skipped(),
        saveResult.inserted(),
        saveResult.updated());
  }
}
