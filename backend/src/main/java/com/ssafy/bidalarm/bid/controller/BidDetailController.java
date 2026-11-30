package com.ssafy.bidalarm.bid.controller;

import com.ssafy.bidalarm.bid.dto.BidDetail;
import com.ssafy.bidalarm.bid.service.BidDetailService;
import com.ssafy.bidalarm.global.response.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 공고 상세 API. FR-BID-03.4 */
@RestController
@RequestMapping("/api/bids")
public class BidDetailController {

  private final BidDetailService bidDetailService;

  public BidDetailController(BidDetailService bidDetailService) {
    this.bidDetailService = bidDetailService;
  }

  @GetMapping("/{bidNo}")
  public ApiResponse<BidDetail> getDetail(@PathVariable String bidNo) {
    throw new UnsupportedOperationException("FR-BID-03.4 미구현");
  }
}
