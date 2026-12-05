package com.ssafy.bidalarm.prespec.service;

/** 사전규격 저장 결과: 저장·건너뜀 건수와 신규·변경 건수 (FR-DATA-09.4, FR-DATA-05.6). */
public record PreSpecSaveResult(int saved, int skipped, int inserted, int updated) {

  public PreSpecSaveResult(int saved, int skipped) {
    this(saved, skipped, 0, 0);
  }
}
