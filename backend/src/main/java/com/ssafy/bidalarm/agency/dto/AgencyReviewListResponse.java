package com.ssafy.bidalarm.agency.dto;

import java.util.List;

/** 기관별 리뷰 목록 한 쪽. FR-REVIEW-02.2 */
public record AgencyReviewListResponse(
    List<AgencyReviewItem> items, int page, int size, long totalCount) {}
