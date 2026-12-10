package com.ssafy.bidalarm.bid.domain;

/** 오늘 올라온 공고의 중분류별 건수. BUG-1348 */
public record TodayFieldCount(String name, long count) {}
