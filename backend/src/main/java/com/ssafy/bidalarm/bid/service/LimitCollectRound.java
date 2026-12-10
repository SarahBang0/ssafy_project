package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** 제한(지역·면허) 수집 한 회차 실행 (FR-DATA-07.5). */
@Service
public class LimitCollectRound {

  private static final Logger log = LoggerFactory.getLogger(LimitCollectRound.class);

  private final Clock clock;
  private final CollectLogMapper collectLogMapper;
  private final CollectLogRecorder recorder;
  private final CollectRangeCalculator calculator;
  private final LimitRangeIngestor ingestor;

  public LimitCollectRound(
      Clock clock,
      CollectLogMapper collectLogMapper,
      CollectLogRecorder recorder,
      CollectRangeCalculator calculator,
      LimitRangeIngestor ingestor) {
    this.clock = clock;
    this.collectLogMapper = collectLogMapper;
    this.recorder = recorder;
    this.calculator = calculator;
    this.ingestor = ingestor;
  }

  public void runOnce() {
    LocalDateTime startedAt = LocalDateTime.now(clock);
    CollectRange range = calculator.calculate(collectLogMapper.findLastBidLimitSuccessEnd());
    if (!range.shouldCollect()) {
      if (range.skipReason() == CollectRange.SkipReason.NO_HISTORY) {
        log.warn("BID_LIMIT 수집 성공 이력이 없어 이번 회차를 건너뜀 (초기 적재 collect.initial-load.limit.enabled 필요)");
      } else {
        log.info("수집할 구간이 없어 이번 회차를 건너뜀");
      }
      return;
    }
    CollectRun run =
        CollectRun.start(
            recorder, clock, CollectJobType.BID_LIMIT, "BID_LIMIT 수집", range, startedAt);
    try {
      LimitSaveResult result = ingestor.ingest(range, run.tally());
      log.info("BID_LIMIT 수집 완료: {}~{} {}", range.startParam(), range.endParam(), result);
    } catch (RuntimeException e) {
      run.fail(e);
      throw e;
    }
    run.succeed();
  }
}
