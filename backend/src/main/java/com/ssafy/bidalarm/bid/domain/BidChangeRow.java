package com.ssafy.bidalarm.bid.domain;

import java.time.LocalDateTime;

/** bid_change 한 줄: 뒤 차수와 앞 차수 사이에서 달라진 항목 하나 (FR-DATA-06.2). */
public record BidChangeRow(
    String bidOrd,
    String prevBidOrd,
    BidChangeType type,
    String oldValue,
    String newValue,
    LocalDateTime changedAt) {}
