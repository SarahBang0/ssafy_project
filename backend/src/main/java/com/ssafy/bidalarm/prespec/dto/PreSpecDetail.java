package com.ssafy.bidalarm.prespec.dto;

import com.ssafy.bidalarm.bid.dto.BidAttachment;
import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import java.time.LocalDateTime;
import java.util.List;

/** 사전규격 상세. FR-PRESPEC-01.2 */
public record PreSpecDetail(
    String preSpecNo,
    String title,
    String orderAgencyName,
    String demandAgencyName,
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
      String memo) {
    throw new UnsupportedOperationException("FR-PRESPEC-01.2 미구현");
  }
}
