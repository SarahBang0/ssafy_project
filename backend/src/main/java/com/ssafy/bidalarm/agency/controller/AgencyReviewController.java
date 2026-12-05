package com.ssafy.bidalarm.agency.controller;

import com.ssafy.bidalarm.agency.dto.AgencyReviewItem;
import com.ssafy.bidalarm.agency.dto.AgencyReviewRequest;
import com.ssafy.bidalarm.agency.service.AgencyReviewService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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

  private final AgencyReviewService agencyReviewService;

  public AgencyReviewController(AgencyReviewService agencyReviewService) {
    this.agencyReviewService = agencyReviewService;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<AgencyReviewItem> create(
      @PathVariable String agencyCode,
      @RequestBody AgencyReviewRequest request,
      @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(agencyReviewService.create(member, agencyCode, request));
  }
}
