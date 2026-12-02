package com.ssafy.bidalarm.prespec.dto;

import com.ssafy.bidalarm.prespec.domain.PreSpec;
import java.time.LocalDateTime;

/** 사전규격 카드 한 장. 07 「사전규격 카드」. FR-WATCH-03.4 (맞춤 목록 MATCH-01도 쓴다) */
public record PreSpecSummary(
    String preSpecNo,
    String title,
    String demandAgencyName,
    Long budgetAmount,
    LocalDateTime opinionCloseAt,
    LocalDateTime registeredAt,
    String attachmentUrl,
    boolean watched) {

  /** pre_spec 행을 카드로 바꾼다. attachmentUrl은 spec_doc_url 값 그대로다. */
  public static PreSpecSummary from(PreSpec p, boolean watched) {
    return new PreSpecSummary(
        p.getPreSpecNo(),
        p.getTitle(),
        p.getDemandAgencyName(),
        p.getBudgetAmount(),
        p.getOpinionCloseAt(),
        p.getRegisteredAt(),
        p.getSpecDocUrl(),
        watched);
  }
}
