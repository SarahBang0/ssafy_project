package com.ssafy.bidalarm.bid.dto;

import jakarta.validation.constraints.PositiveOrZero;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

/** 분류 건수 요청 쿼리. 검색 조건에서 page·size·sort·category를 뺀 것. BUG-1306 */
public record BidCategoryFilterRequest(
    String keyword,
    String agency,
    @PositiveOrZero Long minPrice,
    @PositiveOrZero Long maxPrice,
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate closeFrom,
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate closeTo,
    Boolean negotiation,
    Boolean includeClosed) {

  /** 조건 없음. */
  public static BidCategoryFilterRequest empty() {
    return new BidCategoryFilterRequest(null, null, null, null, null, null, null, null);
  }
}
