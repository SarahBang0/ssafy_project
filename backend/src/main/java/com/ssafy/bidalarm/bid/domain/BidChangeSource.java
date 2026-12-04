package com.ssafy.bidalarm.bid.domain;

import java.time.LocalDateTime;
import java.util.List;

/** 한 차수의 비교할 값 (FR-DATA-06.1). 첨부 이름은 원문 그대로다. */
public record BidChangeSource(
    LocalDateTime closeAt,
    LocalDateTime openAt,
    Long estimatedPrice,
    Long budgetAmount,
    String title,
    List<String> attachmentNames) {}
