package com.ssafy.bidalarm.member.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.member.service.MemberInputValidator;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** 네이버 Client 빈 등록. FR-USER-10.10 */
@Configuration
public class NaverClientConfig {

  @Bean
  public NaverClientProperties naverClientProperties(
      @Value("${naver.client-id:}") String clientId,
      @Value("${naver.client-secret:}") String clientSecret,
      @Value("${naver.connect-timeout:5s}") Duration connectTimeout,
      @Value("${naver.read-timeout:5s}") Duration readTimeout) {
    return new NaverClientProperties(clientId, clientSecret, connectTimeout, readTimeout);
  }

  @Bean
  public NaverClient naverClient(
      NaverClientProperties properties, MemberInputValidator validator, ObjectMapper objectMapper) {
    JdkClientHttpRequestFactory factory =
        new JdkClientHttpRequestFactory(
            HttpClient.newBuilder()
                // BUG-1183: 닫힌 h2 연결을 재사용해 시간 초과가 나서 HTTP/1.1로 고정
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(properties.connectTimeout())
                .build());
    factory.setReadTimeout(properties.readTimeout());
    return new NaverClient(
        RestClient.builder().requestFactory(factory), properties, validator, objectMapper);
  }
}
