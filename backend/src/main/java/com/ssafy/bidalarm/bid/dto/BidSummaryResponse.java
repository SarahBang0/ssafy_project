package com.ssafy.bidalarm.bid.dto;

import java.util.List;

/** 요약 조회 응답. summary가 없으면 null. FR-AI-02.5 */
public record BidSummaryResponse(String bidNoticeNo, String bidNoticeOrd, Summary summary) {

  public record Summary(List<String> lines, String madeAt) {}
}
