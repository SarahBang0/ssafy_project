package com.ssafy.bidalarm.plan.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * 체크리스트 항목 수정 요청 {@code { "title"?: "…", "done"?: true }}. FR-PLAN-02.3
 *
 * <p>본문 전체를 {@link JsonNode}로 받아 「키 없음」과 「null」을 구분한다 (ChecklistAddRequest와 같은 방식).
 */
public record ChecklistUpdateRequest(JsonNode body) {

  @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
  public static ChecklistUpdateRequest of(JsonNode body) {
    return new ChecklistUpdateRequest(body);
  }
}
