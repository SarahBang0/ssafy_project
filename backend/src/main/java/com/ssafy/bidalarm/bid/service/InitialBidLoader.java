package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import java.time.Clock;
import org.springframework.stereotype.Service;

/** 초기 적재 전체 실행 (FR-DATA-03.2). */
@Service
public class InitialBidLoader {

  public InitialBidLoader(
      Clock clock,
      CollectLogMapper collectLogMapper,
      InitialLoadRangeCalculator calculator,
      BidRangeIngestor ingestor) {}

  public IngestResult load() {
    throw new UnsupportedOperationException("미구현");
  }
}
