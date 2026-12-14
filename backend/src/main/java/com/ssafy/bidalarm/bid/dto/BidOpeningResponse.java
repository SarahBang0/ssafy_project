package com.ssafy.bidalarm.bid.dto;

import java.math.BigDecimal;
import java.util.List;

/** 개찰 결과 응답 (FR-BID-07.4). */
public record BidOpeningResponse(
    String bidNo,
    String status,
    String fetchedAt,
    int totalCount,
    FirstPlace firstPlace,
    List<Row> rows) {

  public record FirstPlace(String companyName, Long bidAmount, BigDecimal bidRate, boolean mine) {}

  public record Row(
      Integer rank,
      String companyName,
      Long bidAmount,
      BigDecimal bidRate,
      String remark,
      boolean mine) {}
}
