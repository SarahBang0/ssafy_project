package com.ssafy.bidalarm.bid.scheduler;

import com.ssafy.bidalarm.bid.service.BidChangeBackfill;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** 설정을 켜면 앱 시작 때 변경 내역 일괄 계산을 한 번 부른다 (FR-DATA-06.5). */
@Component
@Order(8)
@ConditionalOnProperty(name = "collect.bid-change.backfill.enabled", havingValue = "true")
public class BidChangeBackfillRunner implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(BidChangeBackfillRunner.class);

  private final BidChangeBackfill backfill;

  public BidChangeBackfillRunner(BidChangeBackfill backfill) {
    this.backfill = backfill;
  }

  @Override
  public void run(ApplicationArguments args) {
    try {
      backfill.run();
    } catch (RuntimeException e) {
      log.error("변경 내역 일괄 계산 실패, 앱은 계속 시작합니다 (설정을 켠 채 재기동하면 다시 시도): {}", e.toString());
    }
  }
}
