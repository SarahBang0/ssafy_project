package com.ssafy.bidalarm.global.client;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** 조달청 Client 빈 등록. 타임아웃은 여기서만 적용한다. */
@Configuration
public class G2bClientConfig {

  @Bean
  public G2bClientProperties g2bClientProperties(
      @Value("${g2b.base-url:https://apis.data.go.kr/1230000/ad/BidPublicInfoService}")
          String baseUrl,
      @Value("${g2b.connect-timeout:5s}") Duration connectTimeout,
      @Value("${g2b.read-timeout:30s}") Duration readTimeout) {
    return new G2bClientProperties(baseUrl, connectTimeout, readTimeout);
  }

  @Bean
  public G2bBidClient g2bBidClient(
      G2bClientProperties properties, @Value("${g2b.service-key:}") String serviceKey) {
    JdkClientHttpRequestFactory factory =
        new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build());
    factory.setReadTimeout(properties.readTimeout());
    return new G2bBidClient(RestClient.builder().requestFactory(factory), properties, serviceKey);
  }

  @Bean
  public G2bRetrySleeper g2bRetrySleeper() {
    return duration -> Thread.sleep(duration.toMillis());
  }
}
