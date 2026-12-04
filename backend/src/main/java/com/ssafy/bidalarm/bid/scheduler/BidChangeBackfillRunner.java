package com.ssafy.bidalarm.bid.scheduler;

import com.ssafy.bidalarm.bid.service.BidChangeBackfill;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;

/** 설정을 켜면 앱 시작 때 변경 내역 일괄 계산을 한 번 부른다 (FR-DATA-06.5). */
public class BidChangeBackfillRunner implements ApplicationRunner {

  private final BidChangeBackfill backfill;

  public BidChangeBackfillRunner(BidChangeBackfill backfill) {
    this.backfill = backfill;
  }

  @Override
  public void run(ApplicationArguments args) {
    throw new UnsupportedOperationException("FR-DATA-06.5 미구현");
  }
}
