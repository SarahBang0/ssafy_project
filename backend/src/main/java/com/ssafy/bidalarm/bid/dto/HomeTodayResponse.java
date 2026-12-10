package com.ssafy.bidalarm.bid.dto;

import java.util.List;

/** 홈 「오늘 올라온 공고」 구역. 분야 카드(fields) 포함. BUG-1348 */
public record HomeTodayResponse(
    long totalCount, List<BidSummary> items, List<HomeFieldResponse> fields) {}
