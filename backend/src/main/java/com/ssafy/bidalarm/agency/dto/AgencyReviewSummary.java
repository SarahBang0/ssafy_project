package com.ssafy.bidalarm.agency.dto;

import java.math.BigDecimal;

/** 기관 리뷰 요약. FR-REVIEW-03.1 */
public record AgencyReviewSummary(long reviewCount, long companyCount, Averages averages) {

  /** 항목별 평균(소수 한 자리). 리뷰가 없으면 세 칸 모두 null. */
  public record Averages(BigDecimal change, BigDecimal payment, BigDecimal communication) {}
}
