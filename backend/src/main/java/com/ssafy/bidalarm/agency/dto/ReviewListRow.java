package com.ssafy.bidalarm.agency.dto;

import java.time.LocalDateTime;

/** 전체 리뷰 목록의 한 행 (기관 코드·이름 포함). FR-REVIEW-06.1 */
public record ReviewListRow(
    Long id,
    String agencyCode,
    String agencyName,
    int ratingChange,
    int ratingPayment,
    int ratingCommunication,
    String content,
    Long memberId,
    String memberStatus,
    Long companyId,
    String companyName,
    LocalDateTime createdAt,
    LocalDateTime updatedAt) {}
