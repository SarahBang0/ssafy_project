package com.ssafy.bidalarm.follow.dto;

import java.time.LocalDateTime;

/** 회사 작성 리뷰의 한 줄. FR-FOLLOW-01.11 */
public record CompanyReviewItem(
    long reviewId,
    String agencyCode,
    String agencyName,
    int ratingChange,
    int ratingPayment,
    int ratingCommunication,
    String summaryLine,
    LocalDateTime createdAt) {}
