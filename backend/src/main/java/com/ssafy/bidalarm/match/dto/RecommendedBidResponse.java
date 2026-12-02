package com.ssafy.bidalarm.match.dto;

import com.ssafy.bidalarm.prespec.dto.PreSpecSummary;
import java.time.LocalDateTime;
import java.util.List;

/** 맞춤 목록 응답. FR-MATCH-01.4 */
public record RecommendedBidResponse(
    List<PreSpecSummary> preSpecs,
    List<RecommendedBidSummary> items,
    int page,
    int size,
    long totalCount,
    LocalDateTime collectedAt) {

  public RecommendedBidResponse(
      List<RecommendedBidSummary> items,
      int page,
      int size,
      long totalCount,
      LocalDateTime collectedAt) {
    this(List.of(), items, page, size, totalCount, collectedAt);
  }
}
