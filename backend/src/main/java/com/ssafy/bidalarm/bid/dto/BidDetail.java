package com.ssafy.bidalarm.bid.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.ssafy.bidalarm.bid.domain.BidNotice;
import java.time.LocalDateTime;
import java.util.List;

/** 공고 상세. FR-BID-03.2 */
public record BidDetail(
    String bidNoticeNo,
    String bidNoticeOrd,
    String title,
    String status,
    String noticeKind,
    String demandAgencyName,
    String noticeAgencyName,
    Long estimatedPrice,
    Long budgetAmount,
    LocalDateTime closeAt,
    LocalDateTime openAt,
    String contractMethod,
    String awardMethodName,
    @JsonProperty("isNegotiation") boolean isNegotiation,
    String detailUrl,
    List<BidAttachment> attachments,
    LocalDateTime collectedAt,
    boolean watched,
    String memo) {

  public static BidDetail from(
      BidNotice notice, List<BidAttachment> attachments, LocalDateTime collectedAt) {
    throw new UnsupportedOperationException("FR-BID-03.2 미구현");
  }
}
