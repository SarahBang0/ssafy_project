package com.ssafy.bidalarm.bid.dto;

import java.util.List;

/** 홈 「오늘 올라온 공고」 분야 카드 하나. BUG-1348 */
public record HomeFieldResponse(String name, long count, List<BidSummary> items) {}
