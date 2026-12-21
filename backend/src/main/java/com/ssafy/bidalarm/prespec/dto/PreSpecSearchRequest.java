package com.ssafy.bidalarm.prespec.dto;

import com.ssafy.bidalarm.prespec.service.PreSpecSearchCondition;
import java.time.LocalDate;

/** 사전규격 검색 요청 쿼리. FR-BID-02.36 (빈 껍데기: 검증·변환은 Green에서) */
public record PreSpecSearchRequest(
    String keyword,
    String agency,
    Long minPrice,
    Long maxPrice,
    LocalDate closeFrom,
    LocalDate closeTo,
    Boolean includeClosed,
    String sort,
    Integer page,
    Integer size) {

  public PreSpecSearchCondition toCondition() {
    throw new UnsupportedOperationException("FR-BID-02.36 미구현");
  }
}
