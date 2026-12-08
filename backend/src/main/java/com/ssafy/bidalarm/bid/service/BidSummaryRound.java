package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.mapper.BidSummaryMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 3줄 요약 만들기 한 회차. FR-AI-02.4 */
@Component
public class BidSummaryRound {

  private static final Logger log = LoggerFactory.getLogger(BidSummaryRound.class);
  private static final int PAGE_SIZE = 50;
  private static final Duration REST = Duration.ofHours(2);

  private final BidSummaryMapper mapper;
  private final BidSummaryService service;
  private final Clock clock;
  private final int batchSize;

  /** 쉬는 공고: 키 → 이 시각까지 건너뜀. NOT_TARGET은 LocalDateTime.MAX. */
  private final Map<String, LocalDateTime> resting = new HashMap<>();

  @Autowired
  public BidSummaryRound(
      BidSummaryMapper mapper,
      BidSummaryService service,
      Clock clock,
      @Value("${ai.summary.batch-size:5}") int batchSize) {
    this.mapper = mapper;
    this.service = service;
    this.clock = clock;
    this.batchSize = batchSize;
  }

  public void runOnce() {
    LocalDateTime now = LocalDateTime.now(clock);
    Set<String> tried = new HashSet<>();
    int saved = 0;
    int failed = 0;
    int skipped = 0;
    int aiCalls = 0;
    long offset = 0;
    while (aiCalls < batchSize) {
      List<BidNotice> page = mapper.findTargets(now, PAGE_SIZE, offset);
      if (page.isEmpty()) {
        break;
      }
      for (BidNotice notice : page) {
        if (aiCalls >= batchSize) {
          break;
        }
        BidSummaryResult result = process(notice, now, tried);
        if (result == null) {
          skipped++;
          offset++;
          continue;
        }
        switch (result) {
          case SAVED -> {
            saved++;
            aiCalls++;
          }
          case FAILED -> {
            failed++;
            aiCalls++;
            offset++;
          }
          case NOT_YET, NOT_TARGET -> {
            skipped++;
            offset++;
          }
          case EXISTS -> {}
        }
      }
      if (page.size() < PAGE_SIZE) {
        break;
      }
    }
    log.info("3줄 요약 회차 끝: 저장 {}건, 실패 {}건, 건너뜀 {}건", saved, failed, skipped);
  }

  /** 한 건 처리. 이미 봤거나 쉬는 중이라 건너뛰면 null. 쉬는 공고 기록도 여기서 고친다. */
  private BidSummaryResult process(BidNotice notice, LocalDateTime now, Set<String> tried) {
    String key = notice.getBidNo() + "|" + notice.getBidOrd();
    LocalDateTime until = resting.get(key);
    if (!tried.add(key) || (until != null && now.isBefore(until))) {
      return null;
    }
    BidSummaryResult result = service.make(notice);
    switch (result) {
      case SAVED, EXISTS -> resting.remove(key);
      case FAILED, NOT_YET -> resting.put(key, now.plus(REST));
      case NOT_TARGET -> resting.put(key, LocalDateTime.MAX);
    }
    return result;
  }
}
