package com.ssafy.bidalarm.agency.dto;

import java.math.BigDecimal;
import java.util.Map;

/** 기관 리뷰 요약. FR-REVIEW-03.1 */
public record AgencyReviewSummary(
    long reviewCount, long companyCount, Averages averages, Distributions distributions) {

  /** 항목별 평균(소수 한 자리). 리뷰가 없으면 세 칸 모두 null. */
  public record Averages(BigDecimal change, BigDecimal payment, BigDecimal communication) {}

  /** 항목별 별점 분포. 키는 "1"~"5", 값은 리뷰 개수. FR-REVIEW-03.2 */
  public record Distributions(
      Map<String, Long> change, Map<String, Long> payment, Map<String, Long> communication) {}
}
