package com.ssafy.bidalarm.follow.controller;

import com.ssafy.bidalarm.follow.dto.FollowResult;
import com.ssafy.bidalarm.follow.dto.UnfollowResult;
import com.ssafy.bidalarm.follow.service.FollowService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 회사 팔로우 API. FR-FOLLOW-01.2 */
@RestController
@RequestMapping("/api/companies/{companyId}/follow")
public class FollowController {

  private final FollowService followService;

  public FollowController(FollowService followService) {
    this.followService = followService;
  }

  @PostMapping
  public ApiResponse<FollowResult> follow(
      @PathVariable long companyId, @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(followService.follow(companyId, member));
  }

  @DeleteMapping
  public ApiResponse<UnfollowResult> unfollow(
      @PathVariable long companyId, @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(followService.unfollow(companyId, member));
  }
}
