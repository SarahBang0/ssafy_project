package com.ssafy.bidalarm.global.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.Map;

/** 실패 응답의 error 칸. details는 있을 때만 나간다. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorBody(String code, String message, Map<String, Object> details) {

  public ErrorBody(String code, String message) {
    this(code, message, null);
  }
}
