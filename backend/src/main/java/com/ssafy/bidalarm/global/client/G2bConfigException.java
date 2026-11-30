package com.ssafy.bidalarm.global.client;

/** 설정 오류 (서비스키 없음 등). */
public class G2bConfigException extends RuntimeException {

  public G2bConfigException(String message) {
    super(message);
  }
}
