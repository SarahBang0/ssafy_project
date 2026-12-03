package com.ssafy.bidalarm.plan.dto;

/** 체크리스트 항목 하나. FR-PLAN-02.1 */
public record ChecklistItemResponse(long itemId, String title, boolean done, int sortOrder) {}
