package com.ssafy.bidalarm.prespec.config;

import com.ssafy.bidalarm.global.client.G2bPreSpecClient;
import com.ssafy.bidalarm.global.client.G2bRetryPolicy;
import com.ssafy.bidalarm.prespec.service.PreSpecCleaner;
import com.ssafy.bidalarm.prespec.service.PreSpecListCollector;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 사전규격 받기·정제 빈 등록 (FR-DATA-09.5). */
@Configuration
public class PreSpecCollectConfig {

  @Bean
  public PreSpecListCollector preSpecListCollector(
      G2bPreSpecClient client, G2bRetryPolicy retryPolicy) {
    return new PreSpecListCollector(client, retryPolicy);
  }

  @Bean
  public PreSpecCleaner preSpecCleaner() {
    return new PreSpecCleaner();
  }
}
