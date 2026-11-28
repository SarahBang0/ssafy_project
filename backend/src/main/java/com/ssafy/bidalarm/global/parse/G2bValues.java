package com.ssafy.bidalarm.global.parse;

import java.time.LocalDateTime;

/** 조달청 API 문자열 값을 안전하게 변환한다 (FR-DATA-04.1). 실패·빈 값은 null. */
public final class G2bValues {

  private G2bValues() {}

  public static String text(String raw) {
    throw new UnsupportedOperationException("FR-DATA-04.1 미구현");
  }

  public static Long amount(String raw) {
    throw new UnsupportedOperationException("FR-DATA-04.1 미구현");
  }

  public static LocalDateTime dateTime(String raw) {
    throw new UnsupportedOperationException("FR-DATA-04.1 미구현");
  }
}
