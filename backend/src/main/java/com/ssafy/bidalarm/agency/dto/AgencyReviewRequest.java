package com.ssafy.bidalarm.agency.dto;

import com.fasterxml.jackson.databind.JsonNode;

/** 리뷰 쓰기 요청. 모르는 키는 무시한다. 별점은 JSON 정수인지 직접 가려 받으려고 JsonNode로 둔다. FR-REVIEW-02.1 */
public record AgencyReviewRequest(
    JsonNode ratingChange, JsonNode ratingPayment, JsonNode ratingCommunication, String content) {}
