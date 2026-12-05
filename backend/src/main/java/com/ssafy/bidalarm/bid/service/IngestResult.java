package com.ssafy.bidalarm.bid.service;

/** 구간 하나를 받아 저장한 결과: 조달청 호출 수, 저장 수, 건너뛴 수, 신규 수, 변경 수. */
public record IngestResult(int callCount, int saved, int skipped, int inserted, int updated) {

  public IngestResult(int callCount, int saved, int skipped) {
    this(callCount, saved, skipped, 0, 0);
  }

  /** 구간별 결과를 더한다 (초기 적재 합계). */
  public IngestResult plus(IngestResult other) {
    return new IngestResult(
        callCount + other.callCount,
        saved + other.saved,
        skipped + other.skipped,
        inserted + other.inserted,
        updated + other.updated);
  }
}
