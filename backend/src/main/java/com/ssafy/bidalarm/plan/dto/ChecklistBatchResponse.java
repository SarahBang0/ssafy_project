package com.ssafy.bidalarm.plan.dto;

import java.util.List;

/** 체크리스트 일괄 추가 결과. FR-PLAN-06.2 */
public record ChecklistBatchResponse(int added, int skipped, List<ChecklistItemResponse> items) {}
