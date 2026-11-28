package com.ssafy.bidalarm.global.client;

/** 조달청이 코드로 알려 준 오류 (본문 resultCode 또는 포털 returnReasonCode). */
public class G2bApiException extends RuntimeException {

  private final String code;

  public G2bApiException(String code, String message) {
    super(message);
    this.code = code;
  }

  public String getCode() {
    return code;
  }

  /** 일일 한도 초과(22)인지. */
  public boolean isQuotaExceeded() {
    throw new UnsupportedOperationException("FR-DATA-01.2 미구현");
  }
}
