package com.ssafy.bidalarm.bid.dto;

/** 응답에 쓰는 차수별 해설. madeAt은 +09:00 문자열. FR-AI-06.5 */
public record BidChangeNoteView(String text, String madeAt) {}
