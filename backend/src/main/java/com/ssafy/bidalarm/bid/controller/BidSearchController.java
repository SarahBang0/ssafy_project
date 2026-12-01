package com.ssafy.bidalarm.bid.controller;

import com.ssafy.bidalarm.bid.dto.BidSearchRequest;
import com.ssafy.bidalarm.bid.dto.BidSearchResponse;
import com.ssafy.bidalarm.bid.service.BidSearchService;
import com.ssafy.bidalarm.global.response.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 공고 검색 API. FR-BID-02.7 */
@RestController
@RequestMapping("/api/bids")
public class BidSearchController {

  private final BidSearchService bidSearchService;

  public BidSearchController(BidSearchService bidSearchService) {
    this.bidSearchService = bidSearchService;
  }

  @GetMapping
  public ApiResponse<BidSearchResponse> search(BidSearchRequest request) {
    return ApiResponse.ok(null);
  }
}
