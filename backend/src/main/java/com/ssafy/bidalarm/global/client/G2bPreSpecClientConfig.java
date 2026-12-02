package com.ssafy.bidalarm.global.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/** 조달청 사전규격 Client 빈 등록. */
@Configuration
public class G2bPreSpecClientConfig {

  @Bean
  public G2bPreSpecClient g2bPreSpecClient(
      G2bClientProperties properties,
      @Value("${g2b.prespec-base-url:" + G2bPreSpecClient.DEFAULT_BASE_URL + "}") String baseUrl,
      @Value("${g2b.service-key:}") String serviceKey) {
    return new G2bPreSpecClient(RestClient.builder(), baseUrl, serviceKey);
  }
}
