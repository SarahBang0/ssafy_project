package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.global.collect.CollectTally;
import org.springframework.stereotype.Service;

/** 구간 하나 받기 → 정제 → 저장 (FR-DATA-07.5). Red 단계 빈 껍데기. */
@Service
public class LimitRangeIngestor {

  public LimitSaveResult ingest(CollectRange range, CollectTally tally) {
    throw new UnsupportedOperationException("FR-DATA-07.5 미구현");
  }
}
