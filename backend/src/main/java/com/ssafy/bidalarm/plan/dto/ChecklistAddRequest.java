package com.ssafy.bidalarm.plan.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * 체크리스트 항목 추가 요청 {@code { "title": "…" }}. FR-PLAN-02.2
 *
 * <p>본문 전체를 {@link JsonNode}로 받아 문자열 title만 통과시킨다 (WatchMemoRequest와 같은 방식).
 */
public record ChecklistAddRequest(JsonNode title) {

  @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
  public static ChecklistAddRequest of(JsonNode body) {
    return new ChecklistAddRequest(body != null && body.isObject() ? body.get("title") : null);
  }

  /** title이 문자열이다. 키가 없거나 null·숫자·객체 등이면 false. */
  public boolean hasTextTitle() {
    return title != null && title.isTextual();
  }

  /** 제목 문자열. {@link #hasTextTitle()}가 true일 때만 부른다. */
  public String text() {
    return title.asText();
  }
}
