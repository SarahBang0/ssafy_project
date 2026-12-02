package com.ssafy.bidalarm.bid.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.ssafy.bidalarm.bid.domain.BidNotice;
import java.time.LocalDateTime;

/** 공고 카드 한 장. FR-BID-01.4 */
public record BidSummary(
    String bidNoticeNo,
    String bidNoticeOrd,
    String title,
    String demandAgencyName,
    Long estimatedPrice,
    Long budgetAmount,
    LocalDateTime closeAt,
    String noticeKind,
    @JsonProperty("isNegotiation") boolean isNegotiation,
    boolean watched) {

  /** 협상에 의한 계약 낙찰방법 코드. FR-BID-02도 쓴다. */
  public static final String NEGOTIATION_CODE = "낙030005";

  public static BidSummary from(BidNotice n) {
    return new BidSummary(
        n.getBidNo(),
        n.getBidOrd(),
        n.getTitle(),
        n.getDemandAgencyName(),
        n.getEstimatedPrice(),
        n.getBudgetAmount(),
        n.getCloseAt(),
        n.getNoticeKind(),
        NEGOTIATION_CODE.equals(n.getAwardMethodCode()),
        false);
  }

  /** watched만 바꾼 새 카드. FR-WATCH-01.3 */
  public BidSummary withWatched(boolean watched) {
    return new BidSummary(
        bidNoticeNo,
        bidNoticeOrd,
        title,
        demandAgencyName,
        estimatedPrice,
        budgetAmount,
        closeAt,
        noticeKind,
        isNegotiation,
        watched);
  }
}
