package com.ssafy.bidalarm.prespec.domain;

import java.time.LocalDateTime;

/** 정제를 마친 사전규격 한 건: pre_spec 칼럼 중 id·collected_at을 뺀 값 + raw_json (FR-DATA-09.3). */
public record CleanedPreSpec(
    String preSpecNo,
    String title,
    String orderAgencyName,
    String demandAgencyName,
    Long budgetAmount,
    LocalDateTime opinionCloseAt,
    LocalDateTime registeredAt,
    LocalDateTime changedAt,
    String bidNoticeNos,
    String specDocUrl,
    String rawJson) {

  /** 필수값(사전규격번호·사업명)이 모두 있는가. */
  public boolean hasRequired() {
    throw new UnsupportedOperationException("FR-DATA-09.3 미구현");
  }
}
