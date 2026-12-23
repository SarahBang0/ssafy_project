package com.ssafy.bidalarm.global.client;

/** 조달청 호출 실패를 로그에 남길 한 줄로. 원인 예외는 넣지 않는다. */
public final class G2bFailures {

  private G2bFailures() {}

  public static String describe(RuntimeException e) {
    if (e instanceof G2bApiException api) {
      return "조달청 코드 " + api.getCode() + " " + api.getMessage();
    }
    return e.getClass().getSimpleName() + " " + e.getMessage();
  }
}
