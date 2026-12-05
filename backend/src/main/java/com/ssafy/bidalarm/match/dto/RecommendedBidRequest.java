package com.ssafy.bidalarm.match.dto;

import com.ssafy.bidalarm.match.service.RecommendedBidSort;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

/** 맞춤 목록 요청 (쪽 번호·크기). FR-MATCH-01.5·01.9 */
public record RecommendedBidRequest(
    @Schema(description = "정렬: score(점수순, 기본)|closeAt(마감 임박순)|price(표시 금액 높은순)")
        @Pattern(regexp = "|score|closeAt|price")
        String sort,
    @Schema(description = "쪽 번호 (1부터). 기본 1") @Min(1) Integer page,
    @Schema(description = "쪽 크기 (1~100). 기본 20") @Min(1) @Max(100) Integer size) {

  /** 빈 값이면 점수순. */
  public RecommendedBidSort sortOrDefault() {
    if ("closeAt".equals(sort)) {
      return RecommendedBidSort.CLOSE_AT;
    }
    if ("price".equals(sort)) {
      return RecommendedBidSort.PRICE;
    }
    return RecommendedBidSort.SCORE;
  }

  /** 빈 값이면 1쪽. */
  public int pageOrDefault() {
    return page == null ? 1 : page;
  }

  /** 빈 값이면 20건. */
  public int sizeOrDefault() {
    return size == null ? 20 : size;
  }
}
