package com.ssafy.bidalarm.bid.controller;

import com.ssafy.bidalarm.bid.service.BidCategoryService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 분류 목록 API. FR-BID-02.20 */
@RestController
@RequestMapping("/api/bids")
public class BidCategoryController {

  private final BidCategoryService bidCategoryService;

  public BidCategoryController(BidCategoryService bidCategoryService) {
    this.bidCategoryService = bidCategoryService;
  }
}
