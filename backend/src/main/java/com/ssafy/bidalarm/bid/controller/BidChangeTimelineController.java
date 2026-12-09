package com.ssafy.bidalarm.bid.controller;

import com.ssafy.bidalarm.bid.dto.BidChangeNoteView;
import com.ssafy.bidalarm.bid.dto.BidChangeTimelineNoteResponse;
import com.ssafy.bidalarm.bid.dto.BidChangeTimelineResponse;
import com.ssafy.bidalarm.bid.service.BidChangeNoteReadService;
import com.ssafy.bidalarm.bid.service.BidChangeTimelineService;
import com.ssafy.bidalarm.global.response.ApiResponse;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 공고 변경 타임라인 API. FR-BID-05.3 */
@RestController
@RequestMapping("/api/bids")
public class BidChangeTimelineController {

  private final BidChangeTimelineService timelineService;

  private final BidChangeNoteReadService noteReadService;

  public BidChangeTimelineController(
      BidChangeTimelineService timelineService, BidChangeNoteReadService noteReadService) {
    this.timelineService = timelineService;
    this.noteReadService = noteReadService;
  }

  @GetMapping("/{bidNo}/changes")
  public ApiResponse<BidChangeTimelineNoteResponse> getTimeline(@PathVariable String bidNo) {
    BidChangeTimelineResponse timeline = timelineService.getTimeline(bidNo);
    Map<String, BidChangeNoteView> notes = noteReadService.findByBidNo(bidNo);
    List<BidChangeTimelineNoteResponse.Step> steps =
        timeline.steps().stream()
            .map(
                s ->
                    new BidChangeTimelineNoteResponse.Step(
                        s.bidNoticeOrd(),
                        s.prevBidOrd(),
                        s.changedAt(),
                        s.changes(),
                        notes.get(s.bidNoticeOrd())))
            .toList();
    return ApiResponse.ok(
        new BidChangeTimelineNoteResponse(timeline.bidNoticeNo(), steps, timeline.collectedAt()));
  }
}
