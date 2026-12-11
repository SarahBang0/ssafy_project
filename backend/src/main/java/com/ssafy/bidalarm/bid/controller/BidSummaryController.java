package com.ssafy.bidalarm.bid.controller;

import com.ssafy.bidalarm.bid.dto.BidSummaryResponse;
import com.ssafy.bidalarm.bid.service.BidSummaryReadService;
import com.ssafy.bidalarm.global.response.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 공고 3줄 요약 조회 API. FR-AI-02.5 */
@RestController
@RequestMapping("/api/bids")
public class BidSummaryController {

  private final BidSummaryReadService service;

  public BidSummaryController(BidSummaryReadService service) {
    this.service = service;
  }

  @GetMapping("/{bidNo}/summary")
  public ApiResponse<BidSummaryResponse> getSummary(@PathVariable String bidNo) {
    return ApiResponse.ok(service.get(bidNo));
  }

  /** 껍데기 (FR-AI-02.7 Red). */
  @PostMapping("/{bidNo}/summary")
  public ApiResponse<BidSummaryResponse> createSummary(@PathVariable String bidNo) {
    return ApiResponse.ok(null);
  }
}
