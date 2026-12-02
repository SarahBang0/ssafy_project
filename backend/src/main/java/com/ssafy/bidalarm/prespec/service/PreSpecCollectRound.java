package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.bid.service.CollectJobType;
import com.ssafy.bidalarm.bid.service.CollectLogRecorder;
import com.ssafy.bidalarm.bid.service.CollectRange;
import com.ssafy.bidalarm.bid.service.CollectRangeCalculator;
import com.ssafy.bidalarm.global.client.G2bApiException;
import com.ssafy.bidalarm.global.collect.CollectTally;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** 사전규격 한 회차 실행 (FR-DATA-09.5). */
@Service
public class PreSpecCollectRound {

  private static final Logger log = LoggerFactory.getLogger(PreSpecCollectRound.class);
  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final long LOOKBACK_DAYS = 7;

  private final Clock clock;
  private final CollectLogMapper collectLogMapper;
  private final CollectLogRecorder recorder;
  private final CollectRangeCalculator calculator;
  private final PreSpecRangeIngestor ingestor;

  public PreSpecCollectRound(
      Clock clock,
      CollectLogMapper collectLogMapper,
      CollectLogRecorder recorder,
      CollectRangeCalculator calculator,
      PreSpecRangeIngestor ingestor) {
    this.clock = clock;
    this.collectLogMapper = collectLogMapper;
    this.recorder = recorder;
    this.calculator = calculator;
    this.ingestor = ingestor;
  }

  public void runOnce() {
    LocalDateTime startedAt = LocalDateTime.now(clock);
    CollectRange calculated = calculator.calculate(collectLogMapper.findLastPreSpecSuccessEnd());
    if (!calculated.shouldCollect()) {
      if (calculated.skipReason() == CollectRange.SkipReason.NO_HISTORY) {
        log.warn("PRE_SPEC 수집 성공 이력이 없어 이번 회차를 건너뜀 (최초 시작 시각 필요)");
      } else {
        log.info("수집할 구간이 없어 이번 회차를 건너뜀");
      }
      return;
    }
    LocalDateTime lookbackStart =
        LocalDateTime.now(clock.withZone(KST))
            .truncatedTo(ChronoUnit.MINUTES)
            .minusDays(LOOKBACK_DAYS);
    LocalDateTime start =
        calculated.start().isBefore(lookbackStart) ? calculated.start() : lookbackStart;
    CollectRange range = CollectRange.of(start, calculated.end());
    long id = recorder.start(CollectJobType.PRE_SPEC, range.start(), range.end(), startedAt);
    CollectTally tally = new CollectTally();
    try {
      PreSpecIngestResult result = ingestor.ingest(range, tally);
      log.info("PRE_SPEC 수집 완료: {}~{} {}", range.startParam(), range.endParam(), result);
    } catch (RuntimeException e) {
      log.error("PRE_SPEC 수집 실패: 구간 {}~{}", range.startParam(), range.endParam(), e);
      recordFailed(id, range, tally, e);
      throw e;
    }
    try {
      recorder.succeed(
          id,
          tally.inserted(),
          tally.updated(),
          tally.failed(),
          tally.retryCount(),
          LocalDateTime.now(clock));
    } catch (RuntimeException e) {
      log.error("PRE_SPEC 수집 이력 SUCCESS 기록 실패: 구간 {}~{}", range.startParam(), range.endParam(), e);
      throw e;
    }
  }

  private void recordFailed(long id, CollectRange range, CollectTally tally, RuntimeException e) {
    try {
      recorder.fail(
          id,
          e instanceof G2bApiException api ? api.getCode() : null,
          e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName(),
          tally.inserted(),
          tally.updated(),
          tally.failed(),
          tally.retryCount(),
          LocalDateTime.now(clock));
    } catch (RuntimeException recordFailure) {
      log.error(
          "PRE_SPEC 수집 이력 FAILED 기록 실패: 구간 {}~{}",
          range.startParam(),
          range.endParam(),
          recordFailure);
      e.addSuppressed(recordFailure);
    }
  }
}
