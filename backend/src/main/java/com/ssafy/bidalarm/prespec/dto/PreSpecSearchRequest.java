package com.ssafy.bidalarm.prespec.dto;

import com.ssafy.bidalarm.bid.service.BidSort;
import com.ssafy.bidalarm.bid.service.BlankText;
import com.ssafy.bidalarm.prespec.service.PreSpecSearchCondition;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

/** 사전규격 검색 요청 쿼리. FR-BID-02.36 */
public record PreSpecSearchRequest(
    String keyword,
    String agency,
    @PositiveOrZero Long minPrice,
    @PositiveOrZero Long maxPrice,
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate closeFrom,
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate closeTo,
    Boolean includeClosed,
    @Pattern(regexp = "|latest|closeAt|price") String sort,
    @Min(1) Integer page,
    @Min(1) @Max(100) Integer size) {

  private static final int MAX_TEXT = 100;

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
    return fits(keyword) && fits(agency);
  }

  private static boolean fits(String s) {
    String trimmed = BlankText.trim(s);
    return trimmed == null || trimmed.length() <= MAX_TEXT;
  }

  /** 빈 값에 기본값(page 1·size 20·latest·includeClosed false)을 채워 검색 조건으로 바꾼다. */
  public PreSpecSearchCondition toCondition() {
    PreSpecSearchCondition c = new PreSpecSearchCondition();
    c.setKeyword(keyword);
    c.setAgency(agency);
    c.setMinPrice(minPrice);
    c.setMaxPrice(maxPrice);
    c.setCloseFrom(closeFrom);
    c.setCloseTo(closeTo);
    c.setIncludeClosed(Boolean.TRUE.equals(includeClosed));
    c.setSort(toSort(sort));
    if (page != null) {
      c.setPage(page);
    }
    if (size != null) {
      c.setSize(size);
    }
    return c;
  }

  private static BidSort toSort(String sort) {
    if ("closeAt".equals(sort)) {
      return BidSort.CLOSE_AT;
    }
    if ("price".equals(sort)) {
      return BidSort.PRICE;
    }
    return BidSort.LATEST;
  }
}
