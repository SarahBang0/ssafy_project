package com.ssafy.bidalarm.bid.dto;

import java.util.List;

/** 분류 목록의 대분류 묶음. FR-BID-02.19 */
public record BidCategoryGroup(String largeName, long count, List<BidCategoryItem> categories) {}
