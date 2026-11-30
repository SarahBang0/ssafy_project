package com.ssafy.bidalarm.global.exception;

import org.springframework.http.HttpStatus;

/** 에러 코드 목록. 코드 문자열은 enum 이름. */
public enum ErrorCode {
  INVALID_INPUT(HttpStatus.BAD_REQUEST, "미구현"),
  INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "미구현");

  private final HttpStatus status;
  private final String defaultMessage;

  ErrorCode(HttpStatus status, String defaultMessage) {
    this.status = status;
    this.defaultMessage = defaultMessage;
  }

  public HttpStatus getStatus() {
    return status;
  }

  public String getDefaultMessage() {
    return defaultMessage;
  }
}
