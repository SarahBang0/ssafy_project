package com.ssafy.bidalarm.agency.controller;

import com.ssafy.bidalarm.agency.dto.AgencyReviewItem;
import com.ssafy.bidalarm.agency.dto.AgencyReviewListRequest;
import com.ssafy.bidalarm.agency.dto.AgencyReviewListResponse;
import com.ssafy.bidalarm.agency.dto.AgencyReviewRequest;
import com.ssafy.bidalarm.agency.dto.AgencyReviewSummary;
import com.ssafy.bidalarm.agency.service.AgencyReviewService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 기관 리뷰 API. FR-REVIEW-02.1 쓰기 */
@RestController
@RequestMapping("/api/agencies/{agencyCode}/reviews")
public class AgencyReviewController {

  private static final String CREATED_EXAMPLE =
      """
      {"success": true,
       "data": {
         "reviewId": 5, "ratingChange": 4, "ratingPayment": 5, "ratingCommunication": 3,
         "content": "대금은 빨리 줬어요\n소통은 보통",
         "author": {"companyId": 3, "companyName": "우리정보", "withdrawn": false},
         "mine": true,
         "createdAt": "2026-12-05T10:00:00+09:00", "updatedAt": "2026-12-05T10:00:00+09:00"},
       "error": null}
      """;

  private static final String INVALID_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "INVALID_INPUT", "message": "별점은 1~5로 골라 주세요"}}
      """;

  private static final String NOT_FOUND_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "AGENCY_NOT_FOUND", "message": "기관을 찾을 수 없어요"}}
      """;

  private static final String CONFLICT_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "REVIEW_ALREADY_EXISTS", "message": "이 기관에는 이미 리뷰를 썼어요",
                 "details": {"reviewId": 5}}}
      """;

  private final AgencyReviewService agencyReviewService;

  public AgencyReviewController(AgencyReviewService agencyReviewService) {
    this.agencyReviewService = agencyReviewService;
  }

  @Operation(
      summary = "기관 리뷰 쓰기: 기관 코드로 리뷰 하나 작성",
      description =
          "로그인한 구성원이 기관마다 한 번만 쓴다. 별점 셋(과업 변경·대금 지급·소통)은 JSON 정수 1~5만, 글은 앞뒤 공백을 뺀 1~1,000자다."
              + " 확인 순서는 탈퇴 회원 401, 없는 기관 404, 이미 쓴 리뷰 409(error.details.reviewId), 입력 400이다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "201",
            description = "작성한 리뷰",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "리뷰", value = CREATED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "별점이 정수 1~5가 아니거나 글이 1~1,000자가 아님",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "없는 기관",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없는 기관", value = NOT_FOUND_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "409",
            description = "이미 이 기관에 리뷰를 씀",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "중복", value = CONFLICT_EXAMPLE)))
      })
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<AgencyReviewItem> create(
      @PathVariable String agencyCode,
      @RequestBody AgencyReviewRequest request,
      @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(agencyReviewService.create(member, agencyCode, request));
  }

  @GetMapping
  public ApiResponse<AgencyReviewListResponse> list(
      @PathVariable String agencyCode,
      AgencyReviewListRequest request,
      @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(agencyReviewService.list(member, agencyCode, request));
  }

  @Operation(summary = "기관 리뷰 요약: 항목별 평균(회사마다 평균 낸 뒤 회사들의 평균)과 리뷰·회사 수")
  @GetMapping("/summary")
  public ApiResponse<AgencyReviewSummary> summary(
      @PathVariable String agencyCode, @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(agencyReviewService.summary(agencyCode));
  }
}
