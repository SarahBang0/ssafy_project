package com.ssafy.bidalarm.prespec.scheduler;

import com.ssafy.bidalarm.prespec.service.PreSpecLinkService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 2시간마다 사전규격 연결 서비스를 부른다 (FR-DATA-10.3). */
@Component
@ConditionalOnProperty(name = "collect.schedule.enabled", havingValue = "true")
public class PreSpecLinkScheduler {

  private static final Logger log = LoggerFactory.getLogger(PreSpecLinkScheduler.class);

  private final PreSpecLinkService service;

  public PreSpecLinkScheduler(PreSpecLinkService service) {
    this.service = service;
  }

  @Scheduled(cron = "0 20 0/2 * * *", zone = "Asia/Seoul")
  public void run() {
    try {
      service.link();
    } catch (RuntimeException e) {
      log.warn("사전규격 연결 실패, 다음 회차에 다시 시도: {}", e.toString());
    }
  }
}
