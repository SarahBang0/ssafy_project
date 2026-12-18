package com.ssafy.bidalarm.agency.controller;

import com.ssafy.bidalarm.agency.dto.ReviewListResponse;
import com.ssafy.bidalarm.agency.service.MyReviewsService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 내가 쓴 기관 리뷰 목록 API. FR-MYPAGE-02.3 (빈 껍데기) */
@RestController
@RequestMapping("/api/members/me/reviews")
public class MyReviewsController {

  private final MyReviewsService myReviewsService;

  public MyReviewsController(MyReviewsService myReviewsService) {
    this.myReviewsService = myReviewsService;
  }

  @GetMapping
  public ApiResponse<ReviewListResponse> list(
      @RequestParam(required = false) Integer page,
      @RequestParam(required = false) Integer size,
      @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(myReviewsService.list(member, page, size));
  }
}
