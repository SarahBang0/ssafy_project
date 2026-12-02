package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.bid.service.CollectJobType;
import com.ssafy.bidalarm.bid.service.CollectLogRecorder;
import com.ssafy.bidalarm.bid.service.CollectRange;
import com.ssafy.bidalarm.bid.service.InitialLoadRangeCalculator;
import com.ssafy.bidalarm.global.client.G2bApiException;
import com.ssafy.bidalarm.global.collect.CollectTally;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** 사전규격 초기 적재 전체 실행 (FR-DATA-09.6). */
@Service
public class InitialPreSpecLoader {

  private static final Logger log = LoggerFactory.getLogger(InitialPreSpecLoader.class);

  private final Clock clock;
  private final CollectLogMapper collectLogMapper;
  private final CollectLogRecorder recorder;
  private final InitialLoadRangeCalculator calculator;
  private final PreSpecRangeIngestor ingestor;

  public InitialPreSpecLoader(
      Clock clock,
      CollectLogMapper collectLogMapper,
      CollectLogRecorder recorder,
      InitialLoadRangeCalculator calculator,
      PreSpecRangeIngestor ingestor) {
    this.clock = clock;
    this.collectLogMapper = collectLogMapper;
    this.recorder = recorder;
    this.calculator = calculator;
    this.ingestor = ingestor;
  }

  public PreSpecIngestResult load() {
    LocalDateTime startedAt = LocalDateTime.now(clock);
    if (collectLogMapper.findLastPreSpecSuccessEnd().isPresent()) {
      log.info("PRE_SPEC 수집 성공 이력이 있어 초기 적재를 건너뜀");
      return new PreSpecIngestResult(0, 0, 0);
    }
    List<CollectRange> ranges = calculator.calculate();
    CollectRange first = ranges.get(0);
    CollectRange last = ranges.get(ranges.size() - 1);
    long id = recorder.start(CollectJobType.PRE_SPEC, first.start(), last.end(), startedAt);
    CollectTally tally = new CollectTally();
    int callCount = 0;
    int saved = 0;
    int skipped = 0;
    int inserted = 0;
    int updated = 0;
    for (CollectRange range : ranges) {
      try {
        PreSpecIngestResult result = ingestor.ingest(range, tally);
        callCount += result.callCount();
        saved += result.saved();
        skipped += result.skipped();
        inserted += result.inserted();
        updated += result.updated();
      } catch (RuntimeException e) {
        log.error("사전규격 초기 적재 실패: 구간 {}~{}", range.startParam(), range.endParam(), e);
        recordFailed(id, range, tally, e);
        throw e;
      }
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
      log.error("사전규격 초기 적재 이력 SUCCESS 기록 실패: 구간 {}~{}", first.startParam(), last.endParam(), e);
      throw e;
    }
    PreSpecIngestResult total =
        new PreSpecIngestResult(callCount, saved, skipped, inserted, updated);
    log.info("사전규격 초기 적재 완료: {}", total);
    return total;
  }

  private void recordFailed(long id, CollectRange range, CollectTally tally, RuntimeException e) {
    String detail = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
    try {
      recorder.fail(
          id,
          e instanceof G2bApiException api ? api.getCode() : null,
          "구간 " + range.startParam() + "~" + range.endParam() + ": " + detail,
          tally.inserted(),
          tally.updated(),
          tally.failed(),
          tally.retryCount(),
          LocalDateTime.now(clock));
    } catch (RuntimeException recordFailure) {
      log.error(
          "사전규격 초기 적재 이력 FAILED 기록 실패: 구간 {}~{}",
          range.startParam(),
          range.endParam(),
          recordFailure);
      e.addSuppressed(recordFailure);
    }
  }
}
