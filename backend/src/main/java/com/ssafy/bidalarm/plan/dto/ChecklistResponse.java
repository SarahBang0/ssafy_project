package com.ssafy.bidalarm.plan.dto;

import java.util.List;

/** 체크리스트 조회 응답 data. FR-PLAN-02.1 */
public record ChecklistResponse(List<ChecklistItemResponse> items) {}
