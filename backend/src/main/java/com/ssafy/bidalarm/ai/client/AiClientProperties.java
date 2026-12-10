package com.ssafy.bidalarm.ai.client;

import java.time.Duration;

/** AI 서버 주소·키·제한 시간. FR-AI-01.6 */
public record AiClientProperties(
    String baseUrl, String internalKey, Duration connectTimeout, Duration readTimeout) {}
