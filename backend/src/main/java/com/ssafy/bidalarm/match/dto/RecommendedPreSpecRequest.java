package com.ssafy.bidalarm.match.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** 맞춤 사전규격 요청 (쪽 번호·크기). FR-MATCH-01.8 */
public record RecommendedPreSpecRequest(
    @Schema(description = "쪽 번호 (1부터). 기본 1") @Min(1) Integer page,
    @Schema(description = "쪽 크기 (1~100). 기본 20") @Min(1) @Max(100) Integer size) {

  /** 빈 값이면 1쪽. */
  public int pageOrDefault() {
    return page == null ? 1 : page;
  }

  /** 빈 값이면 20건. */
  public int sizeOrDefault() {
    return size == null ? 20 : size;
  }
}
