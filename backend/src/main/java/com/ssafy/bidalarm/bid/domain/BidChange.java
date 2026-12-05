package com.ssafy.bidalarm.bid.domain;

/** 달라진 항목 하나: 종류, 앞 값, 뒤 값 (없는 값은 null). */
public record BidChange(BidChangeType type, String oldValue, String newValue) {}
