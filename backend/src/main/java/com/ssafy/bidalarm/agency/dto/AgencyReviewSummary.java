package com.ssafy.bidalarm.agency.dto;

import java.math.BigDecimal;
import java.util.Map;

/** 기관 리뷰 요약. FR-REVIEW-03.1. 평균·분포·companyCount는 확인된 리뷰만(FR-REVIEW-04.6). */
public record AgencyReviewSummary(
    long reviewCount,
    long verifiedCount,
    long companyCount,
    Averages averages,
    Distributions distributions) {

  /** 항목별 평균(소수 한 자리)과 종합 평균 overall(FR-REVIEW-03.4). 리뷰가 없으면 모두 null. */
  public record Averages(
      BigDecimal change, BigDecimal payment, BigDecimal communication, BigDecimal overall) {}

  /** 항목별 별점 분포. 키는 "1"~"5", 값은 리뷰 개수. FR-REVIEW-03.2 */
  public record Distributions(
      Map<String, Long> change, Map<String, Long> payment, Map<String, Long> communication) {}
}
