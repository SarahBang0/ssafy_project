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
    String demandAgencyCode,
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
    return new BidDetail(
        notice.getBidNo(),
        notice.getBidOrd(),
        notice.getTitle(),
        notice.getStatus() == null ? null : notice.getStatus().name(),
        notice.getNoticeKind(),
        notice.getDemandAgencyCode() == null || notice.getDemandAgencyCode().isEmpty()
            ? null
            : notice.getDemandAgencyCode(),
        notice.getDemandAgencyName(),
        notice.getNoticeAgencyName(),
        notice.getEstimatedPrice(),
        notice.getBudgetAmount(),
        notice.getCloseAt(),
        notice.getOpenAt(),
        notice.getContractMethod(),
        notice.getAwardMethodName(),
        BidSummary.NEGOTIATION_CODE.equals(notice.getAwardMethodCode()),
        notice.getDetailUrl(),
        attachments,
        collectedAt,
        false,
        null);
  }

  /** watched·memo만 바꾼 새 상세. FR-WATCH-01.4 */
  public BidDetail withWatch(boolean watched, String memo) {
    return new BidDetail(
        bidNoticeNo,
        bidNoticeOrd,
        title,
        status,
        noticeKind,
        demandAgencyCode,
        demandAgencyName,
        noticeAgencyName,
        estimatedPrice,
        budgetAmount,
        closeAt,
        openAt,
        contractMethod,
        awardMethodName,
        isNegotiation,
        detailUrl,
        attachments,
        collectedAt,
        watched,
        memo);
  }
}
