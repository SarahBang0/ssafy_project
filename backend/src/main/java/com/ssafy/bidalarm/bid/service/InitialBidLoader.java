package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** 초기 적재 전체 실행 (FR-DATA-03.2). */
@Service
public class InitialBidLoader {

  private static final Logger log = LoggerFactory.getLogger(InitialBidLoader.class);

  private final Clock clock;
  private final CollectLogMapper collectLogMapper;
  private final CollectLogRecorder recorder;
  private final InitialLoadRangeCalculator calculator;
  private final BidRangeIngestor ingestor;

  public InitialBidLoader(
      Clock clock,
      CollectLogMapper collectLogMapper,
      CollectLogRecorder recorder,
      InitialLoadRangeCalculator calculator,
      BidRangeIngestor ingestor) {
    this.clock = clock;
    this.collectLogMapper = collectLogMapper;
    this.recorder = recorder;
    this.calculator = calculator;
    this.ingestor = ingestor;
  }

  public IngestResult load() {
    LocalDateTime startedAt = LocalDateTime.now(clock);
    if (collectLogMapper.findLastBidSuccessEnd().isPresent()) {
      log.info("BID 수집 성공 이력이 있어 초기 적재를 건너뜀");
      return new IngestResult(0, 0, 0);
    }
    List<CollectRange> ranges = calculator.calculate();
    CollectRange whole =
        CollectRange.of(ranges.get(0).start(), ranges.get(ranges.size() - 1).end());
    CollectRun run =
        CollectRun.start(recorder, clock, CollectJobType.BID, "초기 적재", whole, startedAt);
    IngestResult total = new IngestResult(0, 0, 0);
    for (CollectRange range : ranges) {
      try {
        total = total.plus(ingestor.ingest(range, run.tally()));
      } catch (RuntimeException e) {
        run.failAt(range, e);
        throw e;
      }
    }
    run.succeed();
    log.info("초기 적재 완료: {}", total);
    return total;
  }
}
