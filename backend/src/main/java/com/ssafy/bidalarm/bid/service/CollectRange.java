package com.ssafy.bidalarm.bid.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** 수집 구간 계산 결과. 수집함(시작·끝, KST) 또는 수집 안 함(이유). */
public record CollectRange(LocalDateTime start, LocalDateTime end, SkipReason skipReason) {

  private static final DateTimeFormatter PARAM_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmm");

  public enum SkipReason {
    NO_HISTORY,
    EMPTY_RANGE
  }

  public static CollectRange of(LocalDateTime start, LocalDateTime end) {
    return new CollectRange(start, end, null);
  }

  public static CollectRange skip(SkipReason reason) {
    return new CollectRange(null, null, reason);
  }

  public boolean shouldCollect() {
    return skipReason == null;
  }

  /** YYYYMMDDHHMM */
  public String startParam() {
    return start.format(PARAM_FORMAT);
  }

  /** YYYYMMDDHHMM */
  public String endParam() {
    return end.format(PARAM_FORMAT);
  }
}
