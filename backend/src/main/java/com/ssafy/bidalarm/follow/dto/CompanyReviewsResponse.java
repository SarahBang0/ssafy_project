package com.ssafy.bidalarm.follow.dto;

import java.util.List;

/** 회사 작성 리뷰 한 쪽. FR-FOLLOW-01.11 */
public record CompanyReviewsResponse(
    List<CompanyReviewItem> items, int page, int size, long totalCount) {}
