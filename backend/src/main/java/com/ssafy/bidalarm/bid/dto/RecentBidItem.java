package com.ssafy.bidalarm.bid.dto;

/** 최근 본 공고 한 줄. FR-BID-08.2 */
public record RecentBidItem(BidSummary bid, boolean closed, boolean canceled) {}
