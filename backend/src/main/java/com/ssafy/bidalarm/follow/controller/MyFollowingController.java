package com.ssafy.bidalarm.follow.controller;

import com.ssafy.bidalarm.follow.dto.MyFollowingResponse;
import com.ssafy.bidalarm.follow.service.MyFollowingService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 내 팔로잉 목록 API. FR-FOLLOW-01.13 */
@RestController
@RequestMapping("/api/me")
public class MyFollowingController {

  private final MyFollowingService myFollowingService;

  public MyFollowingController(MyFollowingService myFollowingService) {
    this.myFollowingService = myFollowingService;
  }

  @Operation(
      summary = "내 팔로잉: 내가 팔로우한 회사 목록",
      description =
          "로그인 필수. page 기본 1, size 기본 20(1~100), sort는 recent(기본)·oldest·name."
              + " 회원이 모두 탈퇴한 회사는 이름 「탈퇴한 회사」, 업종·지역 null로 남는다."
              + " 로그인 없음·탈퇴 회원 401, 잘못된 page·size·sort 400이다.")
  @GetMapping("/following")
  public ApiResponse<MyFollowingResponse> list(
      @RequestParam(required = false) Integer page,
      @RequestParam(required = false) Integer size,
      @RequestParam(required = false) String sort,
      @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(myFollowingService.list(page, size, sort, member));
  }
}
