package com.ssafy.bidalarm.bid.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 분류 목록 응답. FR-BID-02.19 */
public record BidCategoryResponse(List<BidCategoryGroup> groups, LocalDateTime collectedAt) {}
