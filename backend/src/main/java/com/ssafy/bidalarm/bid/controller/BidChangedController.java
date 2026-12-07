package com.ssafy.bidalarm.bid.controller;

import com.ssafy.bidalarm.bid.dto.ChangedBidsResponse;
import com.ssafy.bidalarm.bid.service.BidChangedService;
import com.ssafy.bidalarm.global.response.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 「변경됨」 따로 묻기 API. FR-BID-05.4 */
@RestController
@RequestMapping("/api/bids")
public class BidChangedController {

  private final BidChangedService service;

  public BidChangedController(BidChangedService service) {
    this.service = service;
  }

  @GetMapping("/changed")
  public ApiResponse<ChangedBidsResponse> changed(@RequestParam(required = false) String bidNos) {
    return ApiResponse.ok(service.find(bidNos));
  }
}
