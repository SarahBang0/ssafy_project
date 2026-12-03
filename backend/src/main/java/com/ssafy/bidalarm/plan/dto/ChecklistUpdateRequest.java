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

  /** title·done 중 하나 이상이 있고, 있는 값은 각각 문자열·boolean이다. null이나 다른 타입이면 false. */
  public boolean hasValidFields() {
    if (body == null || !body.isObject() || (!body.has("title") && !body.has("done"))) {
      return false;
    }
    return (!body.has("title") || body.get("title").isTextual())
        && (!body.has("done") || body.get("done").isBoolean());
  }

  /** 보낸 제목. 키가 없으면 null. {@link #hasValidFields()}가 true일 때만 부른다. */
  public String title() {
    return body.has("title") ? body.get("title").asText() : null;
  }

  /** 보낸 완료 여부. 키가 없으면 null. {@link #hasValidFields()}가 true일 때만 부른다. */
  public Boolean done() {
    return body.has("done") ? body.get("done").asBoolean() : null;
  }
}
