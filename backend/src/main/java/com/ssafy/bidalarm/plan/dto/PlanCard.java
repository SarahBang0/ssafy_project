package com.ssafy.bidalarm.plan.dto;

import java.time.LocalDateTime;

/** 보드 카드 한 장. FR-PLAN-01.1 (07 「보드」 PlanCard) */
public record PlanCard(
    long watchId,
    String stage,
    String targetType,
    String bidNoticeNo,
    String preSpecNo,
    String title,
    String demandAgencyName,
    LocalDateTime closeAt,
    boolean closed,
    boolean canceled,
    int checklistDone,
    int checklistTotal) {}
