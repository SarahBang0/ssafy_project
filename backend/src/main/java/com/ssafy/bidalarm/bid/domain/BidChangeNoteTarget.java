package com.ssafy.bidalarm.bid.domain;

/** 변경 해설을 만들 후보 한 건(공고번호, 뒤 차수). FR-AI-06.4 */
public record BidChangeNoteTarget(String bidNo, String bidOrd) {}
