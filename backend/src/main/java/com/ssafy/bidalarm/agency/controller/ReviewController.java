package com.ssafy.bidalarm.agency.controller;

import com.ssafy.bidalarm.agency.dto.AgencyReviewItem;
import com.ssafy.bidalarm.agency.dto.AgencyReviewListRequest;
import com.ssafy.bidalarm.agency.dto.AgencyReviewRequest;
import com.ssafy.bidalarm.agency.dto.ReviewListResponse;
import com.ssafy.bidalarm.agency.service.AgencyReviewService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 리뷰 번호로 부르는 API. FR-REVIEW-02.3 고치기 */
@RestController
@RequestMapping("/api/reviews")
public class ReviewController {

  private static final String DELETED_EXAMPLE =
      """
      {"success": true, "data": null, "error": null}
      """;

  private static final String UNAUTHORIZED_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "UNAUTHORIZED", "message": "로그인이 필요해요"}}
      """;

  private static final String FORBIDDEN_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "FORBIDDEN", "message": "내가 쓴 리뷰만 지울 수 있어요"}}
      """;

  private static final String NOT_FOUND_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "REVIEW_NOT_FOUND", "message": "리뷰를 찾을 수 없어요"}}
      """;

  private final AgencyReviewService agencyReviewService;

  public ReviewController(AgencyReviewService agencyReviewService) {
    this.agencyReviewService = agencyReviewService;
  }

  @Operation(summary = "전체 리뷰 목록 (기관 가리지 않고 최신순·별점순)")
  @GetMapping
  public ApiResponse<ReviewListResponse> list(
      AgencyReviewListRequest request, @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(agencyReviewService.listAll(member, request));
  }

  @Operation(summary = "기관 리뷰 고치기 (내가 쓴 리뷰만)")
  @PutMapping("/{reviewId}")
  public ApiResponse<AgencyReviewItem> update(
      @PathVariable long reviewId,
      @RequestBody AgencyReviewRequest request,
      @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(agencyReviewService.update(member, reviewId, request));
  }

  @Operation(
      summary = "기관 리뷰 지우기 (내가 쓴 리뷰만)",
      description =
          "쓴 회원만 지울 수 있고 DB에서 지운다. 지운 뒤 같은 기관에 다시 쓸 수 있다."
              + " 확인 순서는 Access 없음·탈퇴 회원 401, 없는 리뷰 404, 남의 리뷰 403이다. 번호가 숫자가 아니면 400.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "지움",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "지움", value = DELETED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "Access 없음·만료·탈퇴한 회원",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "로그인 필요", value = UNAUTHORIZED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "403",
            description = "남의 리뷰 (같은 회사 회원·대표 포함)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "남의 리뷰", value = FORBIDDEN_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "없는 리뷰 (이미 지운 리뷰 포함)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없는 리뷰", value = NOT_FOUND_EXAMPLE)))
      })
  @DeleteMapping("/{reviewId}")
  public ApiResponse<Void> delete(
      @PathVariable long reviewId, @AuthenticationPrincipal AuthMember member) {
    agencyReviewService.delete(member, reviewId);
    return ApiResponse.ok(null);
  }
}
