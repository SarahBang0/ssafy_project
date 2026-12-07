package com.ssafy.bidalarm.ai.client;

/** AI 서버 호출 실패. FR-AI-01.6 */
public class AiCallException extends RuntimeException {

  private final AiErrorCode code;

  public AiCallException(AiErrorCode code) {
    super(code.name());
    this.code = code;
  }

  public AiErrorCode code() {
    return code;
  }
}
