package com.ssafy.bidalarm.bid.scheduler;

import com.ssafy.bidalarm.bid.service.BidCollectRound;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 2시간마다 수집 한 회차를 부른다 (FR-DATA-01.6). */
@Component
@ConditionalOnProperty(name = "collect.schedule.enabled", havingValue = "true")
public class BidCollectScheduler {

  private static final Logger log = LoggerFactory.getLogger(BidCollectScheduler.class);

  private final BidCollectRound round;

  public BidCollectScheduler(BidCollectRound round) {
    this.round = round;
  }

  @Scheduled(cron = "0 0 0/2 * * *", zone = "Asia/Seoul")
  public void run() {
    try {
      round.runOnce();
    } catch (RuntimeException e) {
      // 여기서 삼켜야 다음 회차가 계속 돈다. 스택은 01.5가 남기므로 메시지만 (DB 쪽 예외도 기록).
      log.warn("BID 수집 회차 실패, 다음 회차에 다시 시도: {}", e.toString());
    }
  }
}
