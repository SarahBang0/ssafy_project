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
    LocalDateTime noticedAt,
    String contractMethod,
    String awardMethodName,
    @JsonProperty("isNegotiation") boolean isNegotiation,
    String detailUrl,
    List<BidAttachment> attachments,
    LocalDateTime collectedAt,
    boolean watched,
    String memo,
    Long watchId,
    String preSpecNo,
    Integer preSpecLeadDays) {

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
        notice.getNoticedAt(),
        notice.getContractMethod(),
        notice.getAwardMethodName(),
        BidSummary.NEGOTIATION_CODE.equals(notice.getAwardMethodCode()),
        notice.getDetailUrl(),
        attachments,
        collectedAt,
        false,
        null,
        null,
        null,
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
        noticedAt,
        contractMethod,
        awardMethodName,
        isNegotiation,
        detailUrl,
        attachments,
        collectedAt,
        watched,
        memo,
        watchId,
        preSpecNo,
        preSpecLeadDays);
  }

  /** 찜 번호(watchId)만 바꾼 새 상세. FR-WATCH-01.9 */
  public BidDetail withWatchId(Long watchId) {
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
        noticedAt,
        contractMethod,
        awardMethodName,
        isNegotiation,
        detailUrl,
        attachments,
        collectedAt,
        watched,
        memo,
        watchId,
        preSpecNo,
        preSpecLeadDays);
  }

  /** 사전규격 번호·먼저 공개 일수만 바꾼 새 상세. FR-DATA-10.1 */
  public BidDetail withPreSpec(String preSpecNo, Integer preSpecLeadDays) {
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
        noticedAt,
        contractMethod,
        awardMethodName,
        isNegotiation,
        detailUrl,
        attachments,
        collectedAt,
        watched,
        memo,
        watchId,
        preSpecNo,
        preSpecLeadDays);
  }
}
