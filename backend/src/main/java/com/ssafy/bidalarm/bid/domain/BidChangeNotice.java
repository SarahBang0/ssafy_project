package com.ssafy.bidalarm.bid.domain;

import java.time.LocalDateTime;

/** 한 차수의 비교할 값과 원문 (FR-DATA-06.3). 첨부 이름은 rawJson에서 따로 읽는다. */
public record BidChangeNotice(
    String bidOrd,
    LocalDateTime closeAt,
    LocalDateTime openAt,
    Long estimatedPrice,
    Long budgetAmount,
    String title,
    LocalDateTime registeredAt,
    String rawJson) {}
