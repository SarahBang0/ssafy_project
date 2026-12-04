package com.ssafy.bidalarm.global.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/** 조달청 제한 Client 빈 등록. 입찰공고와 같은 주소·타임아웃·서비스키를 쓴다. */
@Configuration
public class G2bLimitClientConfig {

  @Bean
  public G2bLimitClient g2bLimitClient(
      G2bClientProperties properties, @Value("${g2b.service-key:}") String serviceKey) {
    return new G2bLimitClient(RestClient.builder(), properties, serviceKey);
  }
}
