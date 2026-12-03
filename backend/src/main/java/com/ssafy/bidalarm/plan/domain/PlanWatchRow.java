package com.ssafy.bidalarm.plan.domain;

import java.time.LocalDateTime;

/** 포기·되돌리기 뒤 다시 읽은 찜 한 행. FR-PLAN-01.5 */
public record PlanWatchRow(String stage, LocalDateTime gaveUpAt) {}
