package com.ssafy.bidalarm.bid.domain;

import java.time.LocalDateTime;

/** 정제를 마친 공고 한 건: bid_notice 칼럼 중 id·status·collected_at을 뺀 값 + raw_json (FR-DATA-04.2). */
public record CleanedBidNotice(
    String bidNo,
    String bidOrd,
    String noticeKind,
    Boolean isRenotice,
    String prevBidNo,
    String title,
    String demandAgencyCode,
    String demandAgencyName,
    String noticeAgencyCode,
    String noticeAgencyName,
    Long estimatedPrice,
    Long budgetAmount,
    LocalDateTime noticedAt,
    LocalDateTime closeAt,
    LocalDateTime openAt,
    LocalDateTime registeredAt,
    String contractMethod,
    String awardMethodCode,
    String awardMethodName,
    String categoryNo,
    String categoryName,
    String categoryLrgName,
    String categoryMidName,
    String detailUrl,
    String rawJson) {

  /** 필수값(공고번호·차수·공고명)이 모두 있는가. */
  public boolean hasRequired() {
    return bidNo != null && bidOrd != null && title != null;
  }
}
