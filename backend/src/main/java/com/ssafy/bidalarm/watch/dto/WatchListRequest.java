package com.ssafy.bidalarm.watch.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

/** 내 찜 목록 요청 쿼리. FR-WATCH-03.3. 빈 값·생략은 기본값(page 1·size 20·closeAt)이다. */
public record WatchListRequest(
    @Schema(description = "정렬: closeAt(마감순, 기본)만 가능") @Pattern(regexp = "|closeAt") String sort,
    @Schema(description = "쪽 번호 (1부터). 기본 1") @Min(1) Integer page,
    @Schema(description = "쪽 크기 (1~100). 기본 20") @Min(1) @Max(100) Integer size,
    @Schema(description = "탭: ACTIVE·CLOSED·STOPPED (빈 값은 전체)")
        @Pattern(regexp = "|ACTIVE|CLOSED|STOPPED")
        String status,
    @Schema(description = "종류: BID·PRE_SPEC (빈 값은 전체)") @Pattern(regexp = "|BID|PRE_SPEC")
        String type) {

  private static final int DEFAULT_PAGE = 1;
  private static final int DEFAULT_SIZE = 20;

  /** 거르기 탭 (빈 값이면 null = 전체). */
  public String statusOrNull() {
    return status == null || status.isEmpty() ? null : status;
  }

  /** 거르기 종류 (빈 값이면 null = 전체). */
  public String typeOrNull() {
    return type == null || type.isEmpty() ? null : type;
  }

  /** 서버가 쓸 쪽 번호 (빈 값이면 1). */
  public int pageOrDefault() {
    return page == null ? DEFAULT_PAGE : page;
  }

  /** 서버가 쓸 쪽 크기 (빈 값이면 20). */
  public int sizeOrDefault() {
    return size == null ? DEFAULT_SIZE : size;
  }
}
