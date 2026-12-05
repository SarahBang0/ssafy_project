package com.ssafy.bidalarm.bid.scheduler;

import com.ssafy.bidalarm.bid.service.LimitCollectRound;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** 앱 시작 직후 제한 한 회차를 바로 실행한다 (FR-DATA-07.5). */
@Component
@Order(7)
@ConditionalOnProperty(name = "collect.schedule.enabled", havingValue = "true")
public class LimitStartupRunner implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(LimitStartupRunner.class);

  private final LimitCollectRound round;

  public LimitStartupRunner(LimitCollectRound round) {
    this.round = round;
  }

  @Override
  public void run(ApplicationArguments args) {
    try {
      round.runOnce();
    } catch (RuntimeException e) {
      log.error("시작 직후 제한 수집 실패, 앱은 계속 시작합니다: {}", e.toString());
    }
  }
}
