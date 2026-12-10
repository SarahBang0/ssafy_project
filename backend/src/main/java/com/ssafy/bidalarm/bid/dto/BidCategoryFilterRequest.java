package com.ssafy.bidalarm.bid.dto;

import com.ssafy.bidalarm.bid.service.BlankText;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

/** 분류 건수 요청 쿼리. 검색 조건에서 page·size·sort·category를 뺀 것. BUG-1306 */
public record BidCategoryFilterRequest(
    String keyword,
    String agency,
    @Schema(description = "수요기관 코드. 정확히 일치 (대소문자·뒤 공백까지 글자 그대로). 정리 후 20자 이하") String agencyCode,
    @PositiveOrZero Long minPrice,
    @PositiveOrZero Long maxPrice,
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate closeFrom,
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate closeTo,
    Boolean negotiation,
    Boolean includeClosed) {

  private static final int MAX_TEXT = 100;
  private static final int MAX_CODE = 20;

  @AssertTrue
  private boolean isPriceRangeValid() {
    return minPrice == null || maxPrice == null || minPrice <= maxPrice;
  }

  @AssertTrue
  private boolean isCloseRangeValid() {
    return closeFrom == null || closeTo == null || !closeFrom.isAfter(closeTo);
  }

  @AssertTrue
  private boolean isTextLengthValid() {
    return fits(keyword) && fits(agency) && fitsCode(agencyCode);
  }

  private static boolean fits(String s) {
    String trimmed = BlankText.trim(s);
    return trimmed == null || trimmed.length() <= MAX_TEXT;
  }

  private static boolean fitsCode(String s) {
    String trimmed = BlankText.trim(s);
    return trimmed == null || trimmed.length() <= MAX_CODE;
  }

  /** 조건 없음. */
  public static BidCategoryFilterRequest empty() {
    return new BidCategoryFilterRequest(null, null, null, null, null, null, null, null, null);
  }
}
