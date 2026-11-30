package com.ssafy.bidalarm.global.response;

import com.ssafy.bidalarm.global.exception.ErrorCode;

/** 모든 API 응답 { success, data, error }. */
public record ApiResponse<T>(boolean success, T data, ErrorBody error) {

  public static <T> ApiResponse<T> ok(T data) {
    throw new UnsupportedOperationException("미구현");
  }

  public static <T> ApiResponse<T> fail(ErrorCode errorCode, String message) {
    throw new UnsupportedOperationException("미구현");
  }
}
