package com.ssafy.bidalarm.match.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 맞춤 사전규격 응답 (FR-MATCH-01.7). */
public record RecommendedPreSpecResponse(
    List<RecommendedPreSpecSummary> items,
    int page,
    int size,
    long totalCount,
    LocalDateTime collectedAt) {}
