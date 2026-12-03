package com.ssafy.bidalarm.plan.dto;

import java.time.LocalDateTime;

/** 되돌리기 응답 data. gaveUpAt은 늘 null이지만 키는 내려간다. FR-PLAN-01.5 */
public record PlanRestoreResponse(long watchId, String stage, LocalDateTime gaveUpAt) {}
