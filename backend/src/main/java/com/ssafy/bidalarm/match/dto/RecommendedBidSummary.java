package com.ssafy.bidalarm.match.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.ssafy.bidalarm.bid.dto.BidSummary;
import com.ssafy.bidalarm.match.domain.ScoredBidNotice;
import java.time.LocalDateTime;
import java.util.ArrayList;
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
    return from(n, List.of());
  }

  /** includeKeywords: 공백뿐인 키워드를 뺀 원문 목록(SQL과 같은 순서). i번째 matchFlags가 '1'이면 맞은 키워드. */
  public static RecommendedBidSummary from(ScoredBidNotice n, List<String> includeKeywords) {
    List<String> matched = new ArrayList<>();
    String flags = n.getMatchFlags();
    if (flags != null && includeKeywords != null) {
      int len = Math.min(flags.length(), includeKeywords.size());
      for (int i = 0; i < len; i++) {
        if (flags.charAt(i) == '1') {
          matched.add(includeKeywords.get(i));
        }
      }
    }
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
        matched,
        n.getMatchedCategory());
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
