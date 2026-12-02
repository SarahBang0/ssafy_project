package com.ssafy.bidalarm.match.dto;

/** 맞춤 목록 요청 (쪽 번호·크기). FR-MATCH-01.5 */
public record RecommendedBidRequest(Integer page, Integer size) {}
