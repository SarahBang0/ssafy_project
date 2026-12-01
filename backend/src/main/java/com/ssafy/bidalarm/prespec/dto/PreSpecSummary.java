package com.ssafy.bidalarm.prespec.dto;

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
    boolean watched) {}
