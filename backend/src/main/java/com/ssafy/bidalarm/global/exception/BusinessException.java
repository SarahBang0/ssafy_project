package com.ssafy.bidalarm.global.exception;

import java.util.Map;

/** 서비스가 던지는 예외. 공통 처리기가 응답으로 바꾼다. */
public class BusinessException extends RuntimeException {

  private final ErrorCode errorCode;
  private final Map<String, Object> details;

  public BusinessException(ErrorCode errorCode) {
    super(errorCode.getDefaultMessage());
    this.errorCode = errorCode;
    this.details = null;
  }

  public BusinessException(ErrorCode errorCode, String message) {
    super(message);
    this.errorCode = errorCode;
    this.details = null;
  }

  public BusinessException(ErrorCode errorCode, Map<String, Object> details) {
    super(errorCode.getDefaultMessage());
    this.errorCode = errorCode;
    this.details = details;
  }

  public ErrorCode getErrorCode() {
    return errorCode;
  }

  public Map<String, Object> getDetails() {
    return details;
  }
}
