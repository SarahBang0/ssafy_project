package com.ssafy.bidalarm.bid.config;

import com.ssafy.bidalarm.bid.service.BidListCollector;
import com.ssafy.bidalarm.bid.service.BidNoticeCleaner;
import com.ssafy.bidalarm.bid.service.CollectRangeCalculator;
import com.ssafy.bidalarm.global.client.G2bBidClient;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 수집 구간 계산·받기·정제 빈 등록 (FR-DATA-01.5). */
@Configuration
public class BidCollectConfig {

  @Bean
  public CollectRangeCalculator collectRangeCalculator(Clock clock) {
    return new CollectRangeCalculator(clock);
  }

  @Bean
  public BidListCollector bidListCollector(G2bBidClient client) {
    return new BidListCollector(client);
  }

  @Bean
  public BidNoticeCleaner bidNoticeCleaner() {
    return new BidNoticeCleaner();
  }
}
