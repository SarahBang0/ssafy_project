package com.ssafy.bidalarm.match.controller;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.match.dto.RecommendedBidRequest;
import com.ssafy.bidalarm.match.dto.RecommendedBidResponse;
import com.ssafy.bidalarm.match.service.RecommendedBidService;
import com.ssafy.bidalarm.watch.service.WatchedBidMarker;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 맞춤 공고 목록 API. FR-MATCH-01.5 */
@RestController
@RequestMapping("/api/bids")
public class RecommendedBidController {

  private final RecommendedBidService recommendedBidService;
  private final WatchedBidMarker watchedBidMarker;

  public RecommendedBidController(
      RecommendedBidService recommendedBidService, WatchedBidMarker watchedBidMarker) {
    this.recommendedBidService = recommendedBidService;
    this.watchedBidMarker = watchedBidMarker;
  }

  @GetMapping("/recommended")
  public ApiResponse<RecommendedBidResponse> recommend(
      @Valid RecommendedBidRequest request, @AuthenticationPrincipal AuthMember member) {
    throw new UnsupportedOperationException();
  }
}
