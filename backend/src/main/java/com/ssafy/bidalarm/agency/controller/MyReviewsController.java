package com.ssafy.bidalarm.agency.controller;

import com.ssafy.bidalarm.agency.dto.ReviewListResponse;
import com.ssafy.bidalarm.agency.service.MyReviewsService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 내가 쓴 기관 리뷰 목록 API. FR-MYPAGE-02.3 */
@RestController
@RequestMapping("/api/members/me/reviews")
public class MyReviewsController {

  private static final String OK_EXAMPLE =
      """
      {"success": true,
       "data": {
         "items": [{"reviewId": 5, "agencyCode": "A1", "agencyName": "서울시청",
                    "ratingChange": 4, "ratingPayment": 5, "ratingCommunication": 3,
                    "summaryLine": "대금 지급이 빨랐어요",
                    "author": {"companyId": 3, "companyName": "우리정보", "withdrawn": false},
                    "mine": true, "participation": null,
                    "createdAt": "2026-12-17T10:00:00+09:00",
                    "updatedAt": "2026-12-17T10:00:00+09:00"}],
         "page": 1, "size": 20, "totalCount": 1},
       "error": null}
      """;

  private final MyReviewsService myReviewsService;

  public MyReviewsController(MyReviewsService myReviewsService) {
    this.myReviewsService = myReviewsService;
  }

  @Operation(
      summary = "내가 쓴 리뷰 목록: 로그인한 회원이 쓴 기관 리뷰를 최신순으로",
      description =
          "내가 쓴 리뷰만 최신순(같은 초면 번호가 큰 것 먼저)으로 page(기본 1)·size(기본 20, 1~100)쪽씩 준다."
              + " 한 줄 모양은 전체 리뷰 목록과 같고(mine은 항상 true) sort·q는 받지 않는다."
              + " 확인 순서는 로그인 401, 탈퇴한 회원 401, page·size 범위 밖 400이다. 리뷰가 없으면 200에 빈 items다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "내가 쓴 리뷰 한 쪽",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "목록", value = OK_EXAMPLE)))
      })
  @GetMapping
  public ApiResponse<ReviewListResponse> list(
      @RequestParam(required = false) Integer page,
      @RequestParam(required = false) Integer size,
      @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(myReviewsService.list(member, page, size));
  }
}
