package com.ssafy.bidalarm.bid.controller;

import com.ssafy.bidalarm.bid.dto.BidChangeTimelineResponse;
import com.ssafy.bidalarm.bid.service.BidChangeTimelineService;
import com.ssafy.bidalarm.global.response.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 공고 변경 타임라인 API. FR-BID-05.3 (빈 껍데기) */
@RestController
@RequestMapping("/api/bids")
public class BidChangeTimelineController {

  private final BidChangeTimelineService timelineService;

  public BidChangeTimelineController(BidChangeTimelineService timelineService) {
    this.timelineService = timelineService;
  }

  @GetMapping("/{bidNo}/changes")
  public ApiResponse<BidChangeTimelineResponse> getTimeline(@PathVariable String bidNo) {
    throw new UnsupportedOperationException("FR-BID-05.3 미구현");
  }
}
