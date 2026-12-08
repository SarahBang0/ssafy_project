package com.ssafy.bidalarm.follow.service;

import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;

/** 팔로우 목록 정렬 공통 부품. null·빈 값은 recent, 그 밖은 400. FR-FOLLOW-01.12 */
public enum FollowSort {
  RECENT,
  OLDEST,
  NAME;

  public static FollowSort of(String value) {
    if (value == null || value.isEmpty()) {
      return RECENT;
    }
    return switch (value) {
      case "recent" -> RECENT;
      case "oldest" -> OLDEST;
      case "name" -> NAME;
      default -> throw new BusinessException(ErrorCode.INVALID_INPUT);
    };
  }
}
