package com.ssafy.bidalarm.agency.dto;

/** 리뷰 쓰기 요청. 모르는 키는 무시한다. FR-REVIEW-02.1 */
public record AgencyReviewRequest(
    Integer ratingChange, Integer ratingPayment, Integer ratingCommunication, String content) {}
