package com.ssafy.bidalarm.bid.scheduler;

import com.ssafy.bidalarm.bid.service.BidCollectRound;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 2시간마다 수집 한 회차를 부른다 (FR-DATA-01.6). */
@Component
@ConditionalOnProperty(name = "collect.schedule.enabled", havingValue = "true")
public class BidCollectScheduler {

  private final BidCollectRound round;

  public BidCollectScheduler(BidCollectRound round) {
    this.round = round;
  }

  @Scheduled(cron = "0 0 0/2 * * *", zone = "Asia/Seoul")
  public void run() {
    try {
      round.runOnce();
    } catch (RuntimeException e) {
      // 실패는 01.5가 이미 ERROR 로그 행으로 남긴다. 여기서 삼켜야 다음 회차가 계속 돈다.
    }
  }
}
