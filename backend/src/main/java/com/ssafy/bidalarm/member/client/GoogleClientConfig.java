package com.ssafy.bidalarm.member.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.member.service.MemberInputValidator;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** 구글 Client 빈 등록. FR-USER-10.1 */
@Configuration
public class GoogleClientConfig {

  @Bean
  public GoogleClientProperties googleClientProperties(
      @Value("${google.client-id:}") String clientId,
      @Value("${google.client-secret:}") String clientSecret,
      @Value("${google.redirect-uri:http://localhost:5173/auth/google/callback}")
          String redirectUri,
      @Value("${google.connect-timeout:5s}") Duration connectTimeout,
      @Value("${google.read-timeout:5s}") Duration readTimeout) {
    return new GoogleClientProperties(
        clientId, clientSecret, redirectUri, connectTimeout, readTimeout);
  }

  @Bean
  public GoogleClient googleClient(
      GoogleClientProperties properties,
      MemberInputValidator validator,
      ObjectMapper objectMapper,
      Clock clock) {
    JdkClientHttpRequestFactory factory =
        new JdkClientHttpRequestFactory(
            HttpClient.newBuilder()
                // BUG-1183: 닫힌 h2 연결을 재사용해 시간 초과가 나서 HTTP/1.1로 고정
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(properties.connectTimeout())
                .build());
    factory.setReadTimeout(properties.readTimeout());
    return new GoogleClient(
        RestClient.builder().requestFactory(factory), properties, validator, objectMapper, clock);
  }
}
