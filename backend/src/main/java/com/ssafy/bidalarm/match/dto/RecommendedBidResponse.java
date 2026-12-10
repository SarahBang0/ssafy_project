package com.ssafy.bidalarm.match.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 맞춤 목록 응답. FR-MATCH-01.4 */
public record RecommendedBidResponse(
    List<RecommendedBidSummary> items,
    int page,
    int size,
    long totalCount,
    long closingThisWeekCount,
    LocalDateTime collectedAt) {}
