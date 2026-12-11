package com.ssafy.bidalarm.agency.dto;

/** 리뷰 요약 계산용 한 줄. FR-REVIEW-03.1 */
public record AgencyReviewRatingRow(
    long companyId,
    int ratingChange,
    int ratingPayment,
    int ratingCommunication,
    boolean verified) {}
