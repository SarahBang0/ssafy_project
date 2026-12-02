package com.ssafy.bidalarm.bid.scheduler;

import com.ssafy.bidalarm.bid.service.BidCollectRound;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** 앱 시작 직후 공고 한 회차를 바로 실행한다 (FR-DATA-05.8). */
@Component
@Order(4)
@ConditionalOnProperty(name = "collect.schedule.enabled", havingValue = "true")
public class BidStartupRunner implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(BidStartupRunner.class);

  private final BidCollectRound round;

  public BidStartupRunner(BidCollectRound round) {
    this.round = round;
  }

  @Override
  public void run(ApplicationArguments args) {
    try {
      round.runOnce();
    } catch (RuntimeException e) {
      log.error("시작 직후 공고 수집 실패, 앱은 계속 시작합니다: {}", e.toString());
    }
  }
}
