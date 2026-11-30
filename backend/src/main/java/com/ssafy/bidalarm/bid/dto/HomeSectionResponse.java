package com.ssafy.bidalarm.bid.dto;

import java.util.List;

/** 홈 구역 하나. FR-BID-01.4 */
public record HomeSectionResponse(long totalCount, List<BidSummary> items) {}
