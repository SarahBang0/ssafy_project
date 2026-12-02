package com.ssafy.bidalarm.plan.dto;

/** 칸 옮기기 요청. stage는 서비스가 대문자 5값과 정확히 비교한다. FR-PLAN-01.4 */
public record PlanStageRequest(String stage) {}
