package com.ssafy.bidalarm.agency.controller;

import com.ssafy.bidalarm.agency.dto.AgencyReviewItem;
import com.ssafy.bidalarm.agency.dto.AgencyReviewListRequest;
import com.ssafy.bidalarm.agency.dto.AgencyReviewRequest;
import com.ssafy.bidalarm.agency.dto.ReviewListResponse;
import com.ssafy.bidalarm.agency.service.AgencyReviewService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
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

  @Operation(summary = "기관 리뷰 지우기 (내가 쓴 리뷰만)")
  @DeleteMapping("/{reviewId}")
  public ApiResponse<Void> delete(
      @PathVariable long reviewId, @AuthenticationPrincipal AuthMember member) {
    agencyReviewService.delete(member, reviewId);
    return ApiResponse.ok(null);
  }
}
