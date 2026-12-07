package com.ssafy.bidalarm.bid.dto;

import com.ssafy.bidalarm.bid.domain.BidChange;
import java.time.LocalDateTime;
import java.util.List;

public record BidChangeTimelineResponse(
    String bidNoticeNo, List<Step> steps, LocalDateTime collectedAt) {

  public record Step(
      String bidNoticeOrd, String prevBidOrd, LocalDateTime changedAt, List<BidChange> changes) {}
}
