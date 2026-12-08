package com.ssafy.bidalarm.bid.scheduler;

import com.ssafy.bidalarm.bid.service.BidSummaryRound;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 3줄 요약 만들기 정기 실행. FR-AI-02.4 */
@Component
@ConditionalOnProperty(name = "ai.summary.enabled", havingValue = "true")
public class BidSummaryScheduler {

  private static final Logger log = LoggerFactory.getLogger(BidSummaryScheduler.class);

  private final BidSummaryRound round;

  public BidSummaryScheduler(BidSummaryRound round) {
    this.round = round;
  }

  @Scheduled(
      scheduler = "bidSummaryTaskScheduler",
      initialDelay = 60000,
      fixedDelayString = "${ai.summary.delay-ms:300000}")
  public void run() {
    try {
      round.runOnce();
    } catch (Exception e) {
      log.warn("3줄 요약 회차 실패: {}", e.getMessage(), e);
    }
  }
}
