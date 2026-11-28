package com.ssafy.bidalarm.bid.service;

import java.time.LocalDateTime;

/** 수집 구간 계산 결과. 수집함(시작·끝, KST) 또는 수집 안 함(이유). */
public record CollectRange(LocalDateTime start, LocalDateTime end, SkipReason skipReason) {

  public enum SkipReason {
    NO_HISTORY,
    EMPTY_RANGE
  }

  public static CollectRange of(LocalDateTime start, LocalDateTime end) {
    throw new UnsupportedOperationException("FR-DATA-01.1 미구현");
  }

  public static CollectRange skip(SkipReason reason) {
    throw new UnsupportedOperationException("FR-DATA-01.1 미구현");
  }

  public boolean shouldCollect() {
    throw new UnsupportedOperationException("FR-DATA-01.1 미구현");
  }

  /** YYYYMMDDHHMM */
  public String startParam() {
    throw new UnsupportedOperationException("FR-DATA-01.1 미구현");
  }

  /** YYYYMMDDHHMM */
  public String endParam() {
    throw new UnsupportedOperationException("FR-DATA-01.1 미구현");
  }
}
