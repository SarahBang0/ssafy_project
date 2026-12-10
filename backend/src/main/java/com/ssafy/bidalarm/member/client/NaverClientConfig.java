package com.ssafy.bidalarm.member.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.member.service.MemberInputValidator;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/** 네이버 Client 빈 등록. FR-USER-10.10 (껍데기) */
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
    return new NaverClient(RestClient.builder(), properties, validator, objectMapper);
  }
}
