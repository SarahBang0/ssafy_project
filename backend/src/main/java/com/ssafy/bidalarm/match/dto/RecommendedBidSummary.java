package com.ssafy.bidalarm.match.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.ssafy.bidalarm.bid.dto.BidSummary;
import com.ssafy.bidalarm.match.domain.ScoredBidNotice;
import java.time.LocalDateTime;
import java.util.List;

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
    int score,
    List<String> matchedKeywords,
    String matchedCategory) {

  public static RecommendedBidSummary from(ScoredBidNotice n) {
    return new RecommendedBidSummary(
        n.getBidNo(),
        n.getBidOrd(),
        n.getTitle(),
        n.getDemandAgencyName(),
        n.getEstimatedPrice(),
        n.getBudgetAmount(),
        n.getCloseAt(),
        n.getNoticeKind(),
        BidSummary.NEGOTIATION_CODE.equals(n.getAwardMethodCode()),
        false,
        n.getScore(),
        List.of(),
        null);
  }

  public static RecommendedBidSummary from(ScoredBidNotice n, List<String> includeKeywords) {
    return from(n);
  }

  public RecommendedBidSummary withWatched(boolean watched) {
    return new RecommendedBidSummary(
        bidNoticeNo,
        bidNoticeOrd,
        title,
        demandAgencyName,
        estimatedPrice,
        budgetAmount,
        closeAt,
        noticeKind,
        isNegotiation,
        watched,
        score,
        matchedKeywords,
        matchedCategory);
  }
}
