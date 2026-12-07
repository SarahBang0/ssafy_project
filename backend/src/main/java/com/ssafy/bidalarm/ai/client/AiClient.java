package com.ssafy.bidalarm.ai.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.client.RestClient;

/** AI 서버 호출. FR-AI-01.6 */
public class AiClient {

  public AiClient(
      RestClient.Builder builder, AiClientProperties properties, ObjectMapper objectMapper) {}

  public AiAnswer ask(String targetType, String targetNo, String question) {
    throw new UnsupportedOperationException();
  }
}
