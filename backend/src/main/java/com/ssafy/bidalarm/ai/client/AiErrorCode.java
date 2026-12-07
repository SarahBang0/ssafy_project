package com.ssafy.bidalarm.ai.client;

/** AI 서버 호출 실패 종류. FR-AI-01.6 */
public enum AiErrorCode {
  AI_TIMEOUT,
  AI_UNAVAILABLE,
  AI_FAILED,
  TARGET_NOT_FOUND
}
