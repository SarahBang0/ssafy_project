package com.ssafy.bidalarm.plan.dto;

import java.time.LocalDateTime;

/** 포기 응답 data. FR-PLAN-01.5 */
public record PlanGiveUpResponse(long watchId, LocalDateTime gaveUpAt) {}
