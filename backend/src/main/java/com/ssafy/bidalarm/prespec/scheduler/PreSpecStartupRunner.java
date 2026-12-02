package com.ssafy.bidalarm.prespec.scheduler;

import com.ssafy.bidalarm.prespec.service.PreSpecCollectRound;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** 앱 시작 직후 사전규격 한 회차를 바로 실행한다 (FR-DATA-05.8). */
@Component
@Order(5)
@ConditionalOnProperty(name = "collect.schedule.enabled", havingValue = "true")
public class PreSpecStartupRunner implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(PreSpecStartupRunner.class);

  private final PreSpecCollectRound round;

  public PreSpecStartupRunner(PreSpecCollectRound round) {
    this.round = round;
  }

  @Override
  public void run(ApplicationArguments args) {
    try {
      round.runOnce();
    } catch (RuntimeException e) {
      log.error("시작 직후 사전규격 수집 실패, 앱은 계속 시작합니다: {}", e.toString());
    }
  }
}
