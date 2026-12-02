package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.bid.service.CollectRange;
import org.springframework.stereotype.Service;

/** 구간 하나 받기 → 정제 → 저장 (FR-DATA-09.5). */
@Service
public class PreSpecRangeIngestor {

  public PreSpecRangeIngestor(
      PreSpecListCollector collector, PreSpecCleaner cleaner, PreSpecSaver saver) {}

  public PreSpecIngestResult ingest(CollectRange range) {
    throw new UnsupportedOperationException("FR-DATA-09.5 미구현");
  }
}
