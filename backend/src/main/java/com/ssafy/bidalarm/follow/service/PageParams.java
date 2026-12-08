package com.ssafy.bidalarm.follow.service;

import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;

/** 쪽 검사 공통 부품. page 기본 1, size 기본 20, size 1~100. FR-FOLLOW-01.10 */
public record PageParams(int page, int size) {

  private static final int DEFAULT_PAGE = 1;
  private static final int DEFAULT_SIZE = 20;
  private static final int MAX_SIZE = 100;

  /** 빈 값(null)은 기본값, 범위 밖이면 400 INVALID_INPUT. */
  public static PageParams of(Integer page, Integer size) {
    int p = page == null ? DEFAULT_PAGE : page;
    int s = size == null ? DEFAULT_SIZE : size;
    if (p < 1 || s < 1 || s > MAX_SIZE) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    return new PageParams(p, s);
  }

  public long offset() {
    return (long) (page - 1) * size;
  }
}
