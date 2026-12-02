package com.ssafy.bidalarm.plan.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 보드 조회 응답 data. 페이지 없음. FR-PLAN-01.1 */
public record PlanBoardResponse(List<PlanCard> items, LocalDateTime collectedAt) {}
