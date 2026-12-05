package com.ssafy.bidalarm.bid.config;

import com.ssafy.bidalarm.bid.service.LimitCleaner;
import com.ssafy.bidalarm.bid.service.LimitListCollector;
import com.ssafy.bidalarm.global.client.G2bLimitClient;
import com.ssafy.bidalarm.global.client.G2bRetryPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 제한 받기·정제 빈 등록 (FR-DATA-07.5). */
@Configuration
public class LimitCollectConfig {

  @Bean
  public LimitListCollector limitListCollector(G2bLimitClient client, G2bRetryPolicy retryPolicy) {
    return new LimitListCollector(client, retryPolicy);
  }

  @Bean
  public LimitCleaner limitCleaner() {
    return new LimitCleaner();
  }
}
