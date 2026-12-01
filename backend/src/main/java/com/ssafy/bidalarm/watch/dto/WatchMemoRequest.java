package com.ssafy.bidalarm.watch.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * 메모 변경 요청 {@code { "memo": "…" }}. FR-WATCH-02.1
 *
 * <p>본문 전체를 {@link JsonNode}로 받아 「memo 키 없음」(Java null)·「memo: null」({@code NullNode})·문자열·그 밖의 값을
 * 구분한다. 전역 Jackson 설정(숫자→문자열 변환 등)은 건드리지 않는다.
 */
public record WatchMemoRequest(JsonNode memo) {

  @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
  public static WatchMemoRequest of(JsonNode body) {
    return new WatchMemoRequest(body != null && body.isObject() ? body.get("memo") : null);
  }

  /** memo가 문자열이거나 명시적 null이다. 키가 없거나 숫자·객체·배열 등이면 false. */
  public boolean hasValidMemo() {
    return memo != null && (memo.isNull() || memo.isTextual());
  }

  /** 메모 문자열. 명시적 null이면 null. {@link #hasValidMemo()}가 true일 때만 부른다. */
  public String text() {
    return memo.isNull() ? null : memo.asText();
  }
}
