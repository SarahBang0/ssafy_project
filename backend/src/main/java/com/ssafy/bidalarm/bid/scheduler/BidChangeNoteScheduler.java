package com.ssafy.bidalarm.bid.scheduler;

import com.ssafy.bidalarm.bid.service.BidChangeNoteRound;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 변경 해설 만들기 정기 실행. FR-AI-06.4 */
@Component
@ConditionalOnProperty(name = "ai.changenote.enabled", havingValue = "true")
public class BidChangeNoteScheduler {

  private static final Logger log = LoggerFactory.getLogger(BidChangeNoteScheduler.class);

  private final BidChangeNoteRound round;

  public BidChangeNoteScheduler(BidChangeNoteRound round) {
    this.round = round;
  }

  @Scheduled(
      scheduler = "bidChangeNoteTaskScheduler",
      initialDelay = 60000,
      fixedDelayString = "${ai.changenote.fixed-delay:300000}")
  public void run() {
    try {
      round.runOnce();
    } catch (Exception e) {
      log.warn("변경 해설 회차 실패: {}", e.getMessage(), e);
    }
  }
}
