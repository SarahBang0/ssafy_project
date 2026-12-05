package com.ssafy.bidalarm.prespec.scheduler;

import com.ssafy.bidalarm.prespec.service.PreSpecCollectRound;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 2시간마다 사전규격 수집 한 회차를 부른다 (FR-DATA-09.5). */
@Component
@ConditionalOnProperty(name = "collect.schedule.enabled", havingValue = "true")
public class PreSpecCollectScheduler {

  private static final Logger log = LoggerFactory.getLogger(PreSpecCollectScheduler.class);

  private final PreSpecCollectRound round;

  public PreSpecCollectScheduler(PreSpecCollectRound round) {
    this.round = round;
  }

  @Scheduled(cron = "0 0 0/2 * * *", zone = "Asia/Seoul")
  public void run() {
    try {
      round.runOnce();
    } catch (RuntimeException e) {
      log.warn("PRE_SPEC 수집 회차 실패, 다음 회차에 다시 시도: {}", e.toString());
    }
  }
}
