package com.ssafy.bidalarm.bid.service;

import org.springframework.stereotype.Service;

/** 구간 하나 받기 → 정제 → 저장 → 취소 반영 (FR-DATA-01.5). */
@Service
public class BidRangeIngestor {

  public IngestResult ingest(CollectRange range) {
    throw new UnsupportedOperationException("FR-DATA-01.5 미구현");
  }
}
