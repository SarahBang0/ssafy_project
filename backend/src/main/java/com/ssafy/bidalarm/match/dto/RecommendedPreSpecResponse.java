package com.ssafy.bidalarm.match.dto;

import com.ssafy.bidalarm.prespec.dto.PreSpecSummary;
import java.time.LocalDateTime;
import java.util.List;

/** 맞춤 사전규격 응답 (FR-MATCH-01.7). */
public record RecommendedPreSpecResponse(
    List<PreSpecSummary> items, int page, int size, long totalCount, LocalDateTime collectedAt) {}
