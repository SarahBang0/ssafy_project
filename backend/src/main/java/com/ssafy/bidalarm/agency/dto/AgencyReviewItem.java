package com.ssafy.bidalarm.agency.dto;

import java.time.LocalDateTime;

/** 리뷰 하나의 응답 모양 (정한 것 19번). FR-REVIEW-02.1 */
public record AgencyReviewItem(
    long reviewId,
    int ratingChange,
    int ratingPayment,
    int ratingCommunication,
    String content,
    Author author,
    boolean mine,
    ReviewParticipation participation,
    LocalDateTime createdAt,
    LocalDateTime updatedAt) {

  /** 글쓴이 표시. 탈퇴했으면 companyId·companyName은 null. */
  public record Author(Long companyId, String companyName, boolean withdrawn) {}
}
