package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.bid.service.CollectRangeCalculator;
import java.time.Clock;
import org.springframework.stereotype.Service;

/** 사전규격 한 회차 실행 (FR-DATA-09.5). */
@Service
public class PreSpecCollectRound {

  public PreSpecCollectRound(
      Clock clock,
      CollectLogMapper collectLogMapper,
      CollectRangeCalculator calculator,
      PreSpecRangeIngestor ingestor) {}

  public void runOnce() {
    throw new UnsupportedOperationException("FR-DATA-09.5 미구현");
  }
}
