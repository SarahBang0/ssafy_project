package com.ssafy.bidalarm.bid.domain;

import java.math.BigDecimal;

/** 정리한 개찰 결과 한 줄. */
public record BidOpeningRow(
    Integer rank,
    String companyName,
    String businessNo,
    Long bidAmount,
    BigDecimal bidRate,
    String remark) {}
