package com.ssafy.bidalarm.global.client;

/** 코드 없는 호출 실패 (HTTP 오류·타임아웃·JSON 아님·header/body 없음). */
public class G2bCallException extends RuntimeException {

  public G2bCallException(String message, Throwable cause) {
    super(message, cause);
  }
}
