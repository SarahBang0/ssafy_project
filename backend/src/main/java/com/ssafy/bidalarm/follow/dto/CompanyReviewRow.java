package com.ssafy.bidalarm.follow.dto;

import java.time.LocalDateTime;

/** 회사 작성 리뷰 조회 행(본문 포함). FR-FOLLOW-01.11 */
public record CompanyReviewRow(
    long reviewId,
    String agencyCode,
    String agencyName,
    int ratingChange,
    int ratingPayment,
    int ratingCommunication,
    String content,
    LocalDateTime createdAt) {}
