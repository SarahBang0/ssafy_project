package com.ssafy.bidalarm.ai.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** AiClient 빈 등록. FR-AI-01.6 */
@Configuration
public class AiClientConfig {

  @Bean
  public AiClientProperties aiClientProperties(
      @Value("${ai.base-url:}") String baseUrl,
      @Value("${ai.internal-key:}") String internalKey,
      @Value("${ai.connect-timeout:3s}") Duration connectTimeout,
      @Value("${ai.read-timeout:120s}") Duration readTimeout) {
    return new AiClientProperties(baseUrl, internalKey, connectTimeout, readTimeout);
  }

  @Bean
  public AiClient aiClient(AiClientProperties properties, ObjectMapper objectMapper) {
    JdkClientHttpRequestFactory factory =
        new JdkClientHttpRequestFactory(
            HttpClient.newBuilder()
                // BUG-1027: uvicorn이 h2c 업그레이드 요청의 본문을 버려서 HTTP/1.1로 고정
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(properties.connectTimeout())
                .build());
    factory.setReadTimeout(properties.readTimeout());
    return new AiClient(RestClient.builder().requestFactory(factory), properties, objectMapper);
  }
}
