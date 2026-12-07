package com.ssafy.bidalarm.ai.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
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
    throw new UnsupportedOperationException();
  }

  @Bean
  public AiClient aiClient(AiClientProperties properties, ObjectMapper objectMapper) {
    return new AiClient(RestClient.builder(), properties, objectMapper);
  }
}
