package com.ssafy.bidalarm.bid.controller;

import com.ssafy.bidalarm.bid.dto.BidQualificationResponse;
import com.ssafy.bidalarm.bid.service.BidQualificationService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 공고 참가 자격 판정 API. FR-BID-06.4 */
@RestController
@RequestMapping("/api/bids")
public class BidQualificationController {

  private final BidQualificationService service;

  public BidQualificationController(BidQualificationService service) {
    this.service = service;
  }

  @GetMapping("/{bidNo}/qualification")
  public ApiResponse<BidQualificationResponse> getQualification(
      @AuthenticationPrincipal AuthMember authMember, @PathVariable String bidNo) {
    return ApiResponse.ok(service.getQualification(authMember.memberId(), bidNo));
  }
}
