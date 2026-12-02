package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.bid.service.CollectRange;
import com.ssafy.bidalarm.bid.service.InitialLoadRangeCalculator;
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
  private final InitialLoadRangeCalculator calculator;
  private final PreSpecRangeIngestor ingestor;

  public InitialPreSpecLoader(
      Clock clock,
      CollectLogMapper collectLogMapper,
      InitialLoadRangeCalculator calculator,
      PreSpecRangeIngestor ingestor) {
    this.clock = clock;
    this.collectLogMapper = collectLogMapper;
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
    int callCount = 0;
    int saved = 0;
    int skipped = 0;
    for (CollectRange range : ranges) {
      try {
        PreSpecIngestResult result = ingestor.ingest(range);
        callCount += result.callCount();
        saved += result.saved();
        skipped += result.skipped();
      } catch (RuntimeException e) {
        log.error("사전규격 초기 적재 실패: 구간 {}~{}", range.startParam(), range.endParam(), e);
        throw e;
      }
    }
    collectLogMapper.insertPreSpecSuccess(
        ranges.get(0).start(), ranges.get(ranges.size() - 1).end(), startedAt);
    PreSpecIngestResult total = new PreSpecIngestResult(callCount, saved, skipped);
    log.info("사전규격 초기 적재 완료: {}", total);
    return total;
  }
}
