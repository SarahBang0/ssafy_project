package com.ssafy.bidalarm.watch.domain;

/** 공고 번호는 있는데 bid_notice 행이 하나도 없는 찜(데이터 이상). WARN 로그용. FR-WATCH-03.1 */
public record BrokenWatch(long id, String bidNo) {}
