package com.ssafy.bidalarm.agency.dto;

import java.util.List;

/** 전체 리뷰 목록 한 쪽. FR-REVIEW-06.1 */
public record ReviewListResponse(List<ReviewListItem> items, int page, int size, long totalCount) {}
