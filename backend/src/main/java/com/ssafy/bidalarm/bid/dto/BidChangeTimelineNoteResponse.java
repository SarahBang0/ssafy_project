package com.ssafy.bidalarm.bid.dto;

import com.ssafy.bidalarm.bid.domain.BidChange;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 변경 타임라인 응답 + 차수별 해설. FR-AI-06.5 */
public record BidChangeTimelineNoteResponse(
    String bidNoticeNo, List<Step> steps, LocalDateTime collectedAt) {

  public static BidChangeTimelineNoteResponse of(
      BidChangeTimelineResponse timeline, Map<String, BidChangeNoteView> notes) {
    List<Step> steps =
        timeline.steps().stream()
            .map(
                s ->
                    new Step(
                        s.bidNoticeOrd(),
                        s.prevBidOrd(),
                        s.changedAt(),
                        s.changes(),
                        notes.get(s.bidNoticeOrd())))
            .toList();
    return new BidChangeTimelineNoteResponse(timeline.bidNoticeNo(), steps, timeline.collectedAt());
  }

  public record Step(
      String bidNoticeOrd,
      String prevBidOrd,
      LocalDateTime changedAt,
      List<BidChange> changes,
      BidChangeNoteView explanation) {}
}
