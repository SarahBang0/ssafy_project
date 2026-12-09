package com.ssafy.bidalarm.watch.service;

import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.util.Locale;

/** 찜 API의 공고번호·사전규격번호 정리. 두 번호 모두 최대 20자. FR-WATCH-01.1·02.1 */
public final class WatchNumbers {

  private static final int MAX_LENGTH = 20;

  private WatchNumbers() {}

  /** 앞뒤 공백(전각 포함) 제거, 비거나 20자 초과면 400, 대문자 변환. BidNoticeFinder와 같은 규칙. */
  public static String normalize(String number) {
    if (number == null) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    String cleaned = number.strip();
    if (cleaned.isEmpty() || cleaned.length() > MAX_LENGTH) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    return cleaned.toUpperCase(Locale.ROOT);
  }
}
