package com.ssafy.bidalarm.match.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.ssafy.bidalarm.match.domain.ScoredBidNotice;
import java.time.LocalDateTime;

/** 맞춤 공고 카드 한 장 (BidSummary 10칸 + score). FR-MATCH-01.4 */
public record RecommendedBidSummary(
    String bidNoticeNo,
    String bidNoticeOrd,
    String title,
    String demandAgencyName,
    Long estimatedPrice,
    Long budgetAmount,
    LocalDateTime closeAt,
    String noticeKind,
    @JsonProperty("isNegotiation") boolean isNegotiation,
    boolean watched,
    int score) {

  public static RecommendedBidSummary from(ScoredBidNotice n) {
    throw new UnsupportedOperationException();
  }

  public RecommendedBidSummary withWatched(boolean watched) {
    throw new UnsupportedOperationException();
  }
}
