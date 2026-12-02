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
    return preSpecNo != null && title != null;
  }

  /** 원문(raw_json)만 null로 바꾼 사본. 정제 칼럼만 비교할 때 쓴다 (FR-DATA-05.6). */
  public CleanedPreSpec withoutRawJson() {
    return new CleanedPreSpec(
        preSpecNo,
        title,
        orderAgencyName,
        demandAgencyName,
        budgetAmount,
        opinionCloseAt,
        registeredAt,
        changedAt,
        bidNoticeNos,
        specDocUrl,
        null);
  }

  /** bid_notice_nos를 바꾼 사본. */
  public CleanedPreSpec withBidNoticeNos(String value) {
    return new CleanedPreSpec(
        preSpecNo,
        title,
        orderAgencyName,
        demandAgencyName,
        budgetAmount,
        opinionCloseAt,
        registeredAt,
        changedAt,
        value,
        specDocUrl,
        rawJson);
  }
}
