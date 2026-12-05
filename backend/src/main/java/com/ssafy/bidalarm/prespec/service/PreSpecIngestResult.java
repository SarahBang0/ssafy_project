package com.ssafy.bidalarm.prespec.service;

/** 사전규격 구간 하나 적재 결과: 호출 수·저장 수·건너뜀 수·신규 수·변경 수 (FR-DATA-09.5, 05.6). */
public record PreSpecIngestResult(
    int callCount, int saved, int skipped, int inserted, int updated) {

  public PreSpecIngestResult(int callCount, int saved, int skipped) {
    this(callCount, saved, skipped, 0, 0);
  }

  /** 구간별 결과를 더한다 (초기 적재 합계). */
  public PreSpecIngestResult plus(PreSpecIngestResult other) {
    return new PreSpecIngestResult(
        callCount + other.callCount,
        saved + other.saved,
        skipped + other.skipped,
        inserted + other.inserted,
        updated + other.updated);
  }
}
