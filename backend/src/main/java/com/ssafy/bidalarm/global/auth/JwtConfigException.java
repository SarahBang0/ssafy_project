package com.ssafy.bidalarm.global.auth;

/** JWT 설정 오류 (서명 키 없음·짧음 등). */
public class JwtConfigException extends RuntimeException {

  public JwtConfigException(String message) {
    super(message);
  }
}
