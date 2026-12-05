package com.ssafy.bidalarm.bid.service;

/** 제한 저장 결과: 공고 차수 단위 신규·변경 수와 건너뛴 행 수 (FR-DATA-07.4). */
public record LimitSaveResult(int inserted, int updated, int skipped) {

  public LimitSaveResult plus(LimitSaveResult other) {
    return new LimitSaveResult(
        inserted + other.inserted, updated + other.updated, skipped + other.skipped);
  }
}
