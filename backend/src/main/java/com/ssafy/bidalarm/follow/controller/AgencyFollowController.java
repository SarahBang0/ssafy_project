package com.ssafy.bidalarm.follow.controller;

import com.ssafy.bidalarm.follow.dto.AgencyFollowResult;
import com.ssafy.bidalarm.follow.service.AgencyFollowService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 기관 팔로우 API. FR-FOLLOW-03.2 (빈 껍데기) */
@RestController
@RequestMapping("/api/agencies/{agencyCode}/follow")
public class AgencyFollowController {

  private final AgencyFollowService agencyFollowService;

  public AgencyFollowController(AgencyFollowService agencyFollowService) {
    this.agencyFollowService = agencyFollowService;
  }

  @PostMapping
  public ApiResponse<AgencyFollowResult> follow(
      @PathVariable String agencyCode, @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(agencyFollowService.follow(agencyCode, member));
  }
}
