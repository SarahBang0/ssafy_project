package com.ssafy.bidalarm.bid.config;

import com.ssafy.bidalarm.bid.service.BidChangeCalculator;
import com.ssafy.bidalarm.bid.service.BidListCollector;
import com.ssafy.bidalarm.bid.service.BidNoticeCleaner;
import com.ssafy.bidalarm.bid.service.CollectRangeCalculator;
import com.ssafy.bidalarm.global.client.G2bBidClient;
import com.ssafy.bidalarm.global.client.G2bRetryPolicy;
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
  public BidListCollector bidListCollector(G2bBidClient client, G2bRetryPolicy retryPolicy) {
    return new BidListCollector(client, retryPolicy);
  }

  @Bean
  public BidNoticeCleaner bidNoticeCleaner() {
    return new BidNoticeCleaner();
  }

  @Bean
  public BidChangeCalculator bidChangeCalculator() {
    return new BidChangeCalculator();
  }
}
