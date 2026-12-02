package com.ssafy.bidalarm.match.dto;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import java.util.List;

/** 맞춤 공고 조회 결과 (FR-MATCH-01.1). */
public record RecommendedBidResult(long totalCount, List<BidNotice> items) {}
