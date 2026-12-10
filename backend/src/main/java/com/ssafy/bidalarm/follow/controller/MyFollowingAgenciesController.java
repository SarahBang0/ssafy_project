package com.ssafy.bidalarm.follow.controller;

import com.ssafy.bidalarm.follow.dto.MyFollowingAgenciesResponse;
import com.ssafy.bidalarm.follow.service.MyFollowingAgenciesService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 내가 팔로우한 기관 목록 API. FR-FOLLOW-03.5 */
@RestController
@RequestMapping("/api/me")
public class MyFollowingAgenciesController {

  private final MyFollowingAgenciesService myFollowingAgenciesService;

  public MyFollowingAgenciesController(MyFollowingAgenciesService myFollowingAgenciesService) {
    this.myFollowingAgenciesService = myFollowingAgenciesService;
  }

  @Operation(
      summary = "내가 팔로우한 기관 목록",
      description =
          "로그인 필수. page 기본 1, size 기본 20(1~100). 팔로우한 최신순."
              + " 로그인 없음·탈퇴 회원 401, 잘못된 page·size 400이다.")
  @GetMapping("/following-agencies")
  public ApiResponse<MyFollowingAgenciesResponse> list(
      @RequestParam(required = false) Integer page,
      @RequestParam(required = false) Integer size,
      @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(myFollowingAgenciesService.list(page, size, member));
  }
}
