package com.ssafy.bidalarm.global.response;

import com.ssafy.bidalarm.global.exception.ErrorCode;

/** 모든 API 응답 { success, data, error }. */
public record ApiResponse<T>(boolean success, T data, ErrorBody error) {

  public static <T> ApiResponse<T> ok(T data) {
    return new ApiResponse<>(true, data, null);
  }

  public static <T> ApiResponse<T> fail(ErrorCode errorCode, String message) {
    return fail(errorCode.name(), message);
  }

  public static <T> ApiResponse<T> fail(String code, String message) {
    return new ApiResponse<>(false, null, new ErrorBody(code, message));
  }
}
