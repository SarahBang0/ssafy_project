package com.ssafy.bidalarm.global.client;

import java.net.http.HttpClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** 조달청 개찰결과 Client 빈 등록. */
@Configuration
public class G2bAwardClientConfig {

  @Bean
  public G2bAwardClient g2bAwardClient(
      G2bClientProperties properties,
      @Value("${g2b.scsbid-base-url:" + G2bAwardClient.DEFAULT_BASE_URL + "}") String baseUrl,
      @Value("${g2b.service-key:}") String serviceKey) {
    JdkClientHttpRequestFactory factory =
        new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build());
    factory.setReadTimeout(properties.readTimeout());
    return new G2bAwardClient(RestClient.builder().requestFactory(factory), baseUrl, serviceKey);
  }
}
