package com.ssafy.bidalarm.agency.dto;

import java.time.LocalDateTime;

/** 전체 리뷰 목록의 한 줄 (content 없이 summaryLine). FR-REVIEW-06.1 */
public record ReviewListItem(
    long reviewId,
    String agencyCode,
    String agencyName,
    int ratingChange,
    int ratingPayment,
    int ratingCommunication,
    String summaryLine,
    AgencyReviewItem.Author author,
    boolean mine,
    ReviewParticipation participation,
    LocalDateTime createdAt,
    LocalDateTime updatedAt) {}
