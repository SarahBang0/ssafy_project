package com.ssafy.bidalarm.bid.controller;

import com.ssafy.bidalarm.bid.dto.RecentBidListResponse;
import com.ssafy.bidalarm.bid.service.RecentBidService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 최근 본 공고 기록·목록 API. FR-BID-08.1·08.2 */
@RestController
@RequestMapping("/api/members/me/recent-bids")
public class RecentBidController {

  private final RecentBidService recentBidService;

  public RecentBidController(RecentBidService recentBidService) {
    this.recentBidService = recentBidService;
  }

  @PostMapping("/{bidNo}")
  public ApiResponse<Void> record(
      @PathVariable String bidNo, @AuthenticationPrincipal AuthMember member) {
    recentBidService.record(member.memberId(), bidNo);
    return ApiResponse.ok(null);
  }

  @GetMapping
  public ApiResponse<RecentBidListResponse> list(@AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(recentBidService.list(member));
  }
}
