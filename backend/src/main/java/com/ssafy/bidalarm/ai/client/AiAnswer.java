package com.ssafy.bidalarm.ai.client;

import java.util.List;

/** AI 서버의 정상 응답. FR-AI-01.6 */
public record AiAnswer(
    String answer, List<AiCitation> citations, String notice, String docNotice) {}
