package com.ssafy.bidalarm.bid.domain;

/** 분류(대분류·중분류)별 공고 건수. FR-BID-02.18 */
public record BidCategoryCount(String largeName, String midName, long count) {}
