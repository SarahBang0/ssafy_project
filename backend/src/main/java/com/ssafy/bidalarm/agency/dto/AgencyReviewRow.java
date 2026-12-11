package com.ssafy.bidalarm.agency.dto;

import java.time.LocalDateTime;

/** 기관 리뷰 목록의 한 행. FR-REVIEW-02.2 */
public record AgencyReviewRow(
    Long id,
    int ratingChange,
    int ratingPayment,
    int ratingCommunication,
    String content,
    String agencyCode,
    Long memberId,
    String memberStatus,
    Long companyId,
    String companyName,
    LocalDateTime createdAt,
    LocalDateTime updatedAt) {}
