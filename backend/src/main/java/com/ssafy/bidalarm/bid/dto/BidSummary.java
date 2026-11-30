package com.ssafy.bidalarm.bid.dto;

import java.time.LocalDateTime;

/** 공고 카드 한 장. FR-BID-01.4 */
public record BidSummary(
    String bidNoticeNo,
    String bidNoticeOrd,
    String title,
    String demandAgencyName,
    Long estimatedPrice,
    Long budgetAmount,
    LocalDateTime closeAt,
    String noticeKind,
    boolean isNegotiation,
    boolean watched) {}
