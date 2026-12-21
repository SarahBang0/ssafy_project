package com.ssafy.bidalarm.bid.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 최근 본 공고 목록 응답 data. FR-BID-08.2 */
public record RecentBidListResponse(List<RecentBidItem> items, LocalDateTime collectedAt) {}
