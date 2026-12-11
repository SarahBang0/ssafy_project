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

  private static final String LIST_EXAMPLE =
      """
      {"success": true,
       "data": {
         "items": [
           {"reviewId": 5, "ratingChange": 4, "ratingPayment": 5, "ratingCommunication": 3,
            "content": "대금은 빨리 줬어요",
            "author": {"companyId": 3, "companyName": "우리정보", "withdrawn": false},
            "mine": false,
            "createdAt": "2026-12-05T10:00:00+09:00", "updatedAt": "2026-12-05T10:00:00+09:00"},
           {"reviewId": 2, "ratingChange": 2, "ratingPayment": 3, "ratingCommunication": 2,
            "content": "과업이 자주 바뀌었어요",
            "author": {"companyId": null, "companyName": null, "withdrawn": true},
            "mine": false,
            "createdAt": "2026-12-01T09:00:00+09:00", "updatedAt": "2026-12-01T09:00:00+09:00"}],
         "page": 1, "size": 20, "totalCount": 2},
       "error": null}
      """;

  private static final String LIST_INVALID_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "INVALID_INPUT", "message": "요청 값이 올바르지 않습니다."}}
      """;

  private static final String UNAUTHORIZED_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "UNAUTHORIZED", "message": "로그인이 필요해요"}}
      """;

  private static final String SUMMARY_EXAMPLE =
      """
      {"success": true,
       "data": {
         "reviewCount": 3, "verifiedCount": 3, "companyCount": 2,
         "averages": {"change": 4.0, "payment": 3.0, "communication": 3.0, "overall": 3.3},
         "distributions": {
           "change": {"1": 1, "2": 0, "3": 0, "4": 0, "5": 2},
           "payment": {"1": 0, "2": 0, "3": 3, "4": 0, "5": 0},
           "communication": {"1": 0, "2": 0, "3": 3, "4": 0, "5": 0}}},
       "error": null}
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

  @Operation(
      summary = "기관별 리뷰 목록: 기관 코드로 리뷰 한 쪽",
      description =
          "로그인 없이 부른다 (선택 인증). sort는 latest(기본, 쓴 시각 내림차순)·rating(세 별점 합이 높은 순) 두 값만 쓰고,"
              + " 같으면 쓴 시각 내림차순 → 번호 내림차순이다. 없거나 빈 값이면 latest. page(기본 1)·size(기본 20, 1~100)쪽씩 준다."
              + " 글쓴이는 지금 회사만 보이고, 탈퇴한 회원의 리뷰는 author.withdrawn이 true다. mine은 쓴 회원이 볼 때만 true다."
              + " 기관 코드는 받은 글자 그대로 비교한다 (대소문자·앞뒤 공백을 고치지 않음).",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "리뷰 목록 한 쪽 (리뷰가 없으면 빈 items)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "목록", value = LIST_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "sort가 latest·rating이 아님, page·size 범위 밖이거나 숫자가 아님",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = LIST_INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "Access 토큰이 만료되었거나 잘못됨",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "인증 실패", value = UNAUTHORIZED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "없는 기관",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없는 기관", value = NOT_FOUND_EXAMPLE)))
      })
  @GetMapping
  public ApiResponse<AgencyReviewListResponse> list(
      @PathVariable String agencyCode,
      AgencyReviewListRequest request,
      @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(agencyReviewService.list(member, agencyCode, request));
  }

  @Operation(
      summary = "기관 리뷰 요약: 항목별 평균(회사마다 평균 낸 뒤 회사들의 평균)과 리뷰·회사 수",
      description =
          "로그인 없이 부른다 (선택 인증). 부를 때마다 계산한다. 항목(과업 변경·대금 지급·소통)마다 같은 회사 리뷰를 먼저 평균 내고,"
              + " 회사 평균들을 다시 평균 낸 뒤 마지막에 한 번만 소수 첫째 자리로 반올림(HALF_UP)한다."
              + " distributions는 항목마다 별점 1~5의 리뷰 개수다 (평균은 회사 단위, 분포는 리뷰 단위)."
              + " 평균·분포·companyCount는 입찰 참가가 확인된 회사(이 기관 코드의 참가 이력이 있는 회사)의 리뷰만 센다 (D-106)."
              + " reviewCount는 전체 리뷰 수, verifiedCount는 확인된 리뷰 수다."
              + " 탈퇴한 회원의 리뷰도 들어간다. 확인된 리뷰가 없으면 평균 세 칸과 overall은 null(키는 있음), 분포는 모두 0이다."
              + " 기관 코드는 받은 글자 그대로 비교한다. Access가 만료·잘못되면 401.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "리뷰 요약",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "요약", value = SUMMARY_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "Access 토큰이 만료되었거나 잘못됨",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "인증 실패", value = UNAUTHORIZED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "없는 기관",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없는 기관", value = NOT_FOUND_EXAMPLE)))
      })
  @GetMapping("/summary")
  public ApiResponse<AgencyReviewSummary> summary(@PathVariable String agencyCode) {
    return ApiResponse.ok(agencyReviewService.summary(agencyCode));
  }
}
