package com.ssafy.bidalarm.ai.client;

import java.util.List;

/** AI 서버 POST /summary의 정상 응답. FR-AI-02.3 */
public record AiSummary(List<String> lines) {}
