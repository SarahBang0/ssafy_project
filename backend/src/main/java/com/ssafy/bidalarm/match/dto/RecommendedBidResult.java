package com.ssafy.bidalarm.match.dto;

import com.ssafy.bidalarm.match.domain.ScoredBidNotice;
import java.util.List;

/** 맞춤 공고 조회 결과 (FR-MATCH-01.1·01.3·FR-BID-01.23). */
public record RecommendedBidResult(
    long totalCount, long closingThisWeekCount, List<ScoredBidNotice> items) {}
