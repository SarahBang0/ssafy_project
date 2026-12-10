package com.ssafy.bidalarm.agency.dto;

/** 기관별 리뷰 목록 쿼리 (FR-REVIEW-02.2). 값 검사는 서비스에서 한다. */
public record AgencyReviewListRequest(String sort, Integer page, Integer size, String q) {}
