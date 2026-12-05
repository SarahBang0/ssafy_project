package com.ssafy.bidalarm.agency.scheduler;

import com.ssafy.bidalarm.agency.service.AgencyBackfill;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** 앱이 켜질 때마다 agency를 채운다 (FR-REVIEW-01.5). */
@Component
public class AgencyBackfillRunner implements ApplicationRunner {

  private final AgencyBackfill backfill;

  public AgencyBackfillRunner(AgencyBackfill backfill) {
    this.backfill = backfill;
  }

  @Override
  public void run(ApplicationArguments args) {}
}
