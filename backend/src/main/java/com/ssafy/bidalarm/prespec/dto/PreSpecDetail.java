package com.ssafy.bidalarm.prespec.dto;

import com.ssafy.bidalarm.bid.dto.BidAttachment;
import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** 사전규격 상세. FR-PRESPEC-01.2 */
public record PreSpecDetail(
    String preSpecNo,
    String title,
    String orderAgencyName,
    String demandAgencyName,
    String agencyCode,
    Long budgetAmount,
    LocalDateTime opinionCloseAt,
    LocalDateTime registeredAt,
    List<String> bidNoticeNos,
    List<BidAttachment> attachments,
    Integer deliveryDays,
    LocalDateTime deliveryDeadline,
    LocalDateTime collectedAt,
    boolean watched,
    String memo) {

  /** 정제 행과 raw_json 값으로 상세를 만든다. */
  public static PreSpecDetail from(
      CleanedPreSpec row,
      PreSpecRawValues raw,
      LocalDateTime collectedAt,
      boolean watched,
      String memo,
      String agencyCode) {
    return new PreSpecDetail(
        row.preSpecNo(),
        row.title(),
        row.orderAgencyName(),
        row.demandAgencyName(),
        agencyCode,
        row.budgetAmount(),
        row.opinionCloseAt(),
        row.registeredAt(),
        splitBidNoticeNos(row.bidNoticeNos()),
        raw.attachments(),
        raw.deliveryDays(),
        raw.deliveryDeadline(),
        collectedAt,
        watched,
        memo);
  }

  /** 찜 여부·메모만 바꾼 사본. FR-PRESPEC-01.6 */
  public PreSpecDetail withWatch(boolean watched, String memo) {
    return new PreSpecDetail(
        preSpecNo,
        title,
        orderAgencyName,
        demandAgencyName,
        agencyCode,
        budgetAmount,
        opinionCloseAt,
        registeredAt,
        bidNoticeNos,
        attachments,
        deliveryDays,
        deliveryDeadline,
        collectedAt,
        watched,
        memo);
  }

  private static List<String> splitBidNoticeNos(String joined) {
    if (joined == null) {
      return List.of();
    }
    Set<String> nos = new LinkedHashSet<>();
    for (String piece : joined.split(",")) {
      String no = piece.strip();
      if (!no.isEmpty()) {
        nos.add(no);
      }
    }
    return List.copyOf(nos);
  }
}
