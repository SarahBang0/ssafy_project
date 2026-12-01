package com.ssafy.bidalarm.bid.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 공고 검색 응답. FR-BID-02.6 */
public record BidSearchResponse(
    List<BidSummary> items, int page, int size, long totalCount, LocalDateTime collectedAt) {}
