package com.ssafy.bidalarm.agency.scheduler;

import com.ssafy.bidalarm.agency.service.AgencyBackfill;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** 앱이 켜질 때마다 agency를 채운다 (FR-REVIEW-01.5). */
@Component
@Order(9)
public class AgencyBackfillRunner implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(AgencyBackfillRunner.class);

  private final AgencyBackfill backfill;

  public AgencyBackfillRunner(AgencyBackfill backfill) {
    this.backfill = backfill;
  }

  @Override
  public void run(ApplicationArguments args) {
    try {
      backfill.run();
    } catch (RuntimeException e) {
      log.error("agency 채우기 실패, 앱은 계속 시작합니다: {}", e.toString());
    }
  }
}
