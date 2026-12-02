package com.ssafy.bidalarm.bid.service;

/** 공고 저장 결과: 저장·건너뜀 건수와 신규·변경 건수 (FR-DATA-01.4, FR-DATA-05.3). */
public record SaveResult(int saved, int skipped, int inserted, int updated) {

  public SaveResult(int saved, int skipped) {
    this(saved, skipped, 0, 0);
  }
}
