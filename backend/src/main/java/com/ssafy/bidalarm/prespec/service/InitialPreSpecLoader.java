package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.bid.service.InitialLoadRangeCalculator;
import java.time.Clock;
import org.springframework.stereotype.Service;

/** 사전규격 초기 적재 전체 실행 (FR-DATA-09.6). */
@Service
public class InitialPreSpecLoader {

  public InitialPreSpecLoader(
      Clock clock,
      CollectLogMapper collectLogMapper,
      InitialLoadRangeCalculator calculator,
      PreSpecRangeIngestor ingestor) {}

  public PreSpecIngestResult load() {
    throw new UnsupportedOperationException("FR-DATA-09.6 미구현");
  }
}
