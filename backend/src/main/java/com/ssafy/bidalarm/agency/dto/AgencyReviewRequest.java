package com.ssafy.bidalarm.agency.dto;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;

/** 리뷰 쓰기 요청. 모르는 키는 무시한다. 별점은 JSON 정수인지 직접 가려 받으려고 JsonNode로 둔다. FR-REVIEW-02.1 */
public record AgencyReviewRequest(
    @Schema(
            implementation = Integer.class,
            minimum = "1",
            maximum = "5",
            example = "4",
            description = "과업 변경 별점")
        JsonNode ratingChange,
    @Schema(
            implementation = Integer.class,
            minimum = "1",
            maximum = "5",
            example = "5",
            description = "대금 지급 별점")
        JsonNode ratingPayment,
    @Schema(
            implementation = Integer.class,
            minimum = "1",
            maximum = "5",
            example = "3",
            description = "소통 별점")
        JsonNode ratingCommunication,
    @Schema(example = "대금은 빨리 줬어요", description = "앞뒤 공백을 뺀 1~1,000자") String content) {}
