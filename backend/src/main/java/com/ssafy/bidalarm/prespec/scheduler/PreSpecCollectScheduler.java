package com.ssafy.bidalarm.prespec.scheduler;

import com.ssafy.bidalarm.prespec.service.PreSpecCollectRound;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 2시간마다 사전규격 수집 한 회차를 부른다 (FR-DATA-09.5). */
@Component
@ConditionalOnProperty(name = "collect.schedule.enabled", havingValue = "true")
public class PreSpecCollectScheduler {

  public PreSpecCollectScheduler(PreSpecCollectRound round) {}

  @Scheduled(cron = "0 0 0/2 * * *", zone = "Asia/Seoul")
  public void run() {
    throw new UnsupportedOperationException("FR-DATA-09.5 미구현");
  }
}
