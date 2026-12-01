package com.ssafy.bidalarm.bid.dto;

import com.ssafy.bidalarm.bid.service.BidSearchCondition;
import com.ssafy.bidalarm.bid.service.BidSort;
import com.ssafy.bidalarm.bid.service.BlankText;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

/** 공고 검색 요청 쿼리. FR-BID-02.7 */
public record BidSearchRequest(
    @Schema(description = "제목 검색어. 공백으로 나눈 낱말을 모두 포함 (AND). 정리 후 100자 이하") String keyword,
    @Schema(description = "기관명 일부. 정리 후 100자 이하") String agency,
    @Schema(description = "추정가격 하한(원)") @PositiveOrZero Long minPrice,
    @Schema(description = "추정가격 상한(원)") @PositiveOrZero Long maxPrice,
    @Schema(description = "마감일 시작 (yyyy-MM-dd)") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate closeFrom,
    @Schema(description = "마감일 끝 (yyyy-MM-dd)") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate closeTo,
    @Schema(description = "공고 분류. 정리 후 100자 이하") String category,
    @Schema(description = "true면 협상에 의한 계약만 (true/false)") Boolean negotiation,
    @Schema(description = "true면 마감된 공고도 포함 (true/false). 기본 false") Boolean includeClosed,
    @Schema(description = "정렬: latest(기본)|closeAt|price") @Pattern(regexp = "|latest|closeAt|price")
        String sort,
    @Schema(description = "쪽 번호 (1부터). 기본 1") @Min(1) Integer page,
    @Schema(description = "쪽 크기 (1~100). 기본 20") @Min(1) @Max(100) Integer size) {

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
    return fits(keyword) && fits(agency) && fits(category);
  }

  private static boolean fits(String s) {
    String trimmed = BlankText.trim(s);
    return trimmed == null || trimmed.length() <= MAX_TEXT;
  }

  /** 빈 값에 기본값(page 1·size 20·latest·includeClosed false)을 채워 검색 조건으로 바꾼다. */
  public BidSearchCondition toCondition() {
    BidSearchCondition c = new BidSearchCondition();
    c.setKeyword(keyword);
    c.setAgency(agency);
    c.setMinPrice(minPrice);
    c.setMaxPrice(maxPrice);
    c.setCloseFrom(closeFrom);
    c.setCloseTo(closeTo);
    c.setCategory(category);
    c.setNegotiation(negotiation);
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
