package com.ssafy.bidalarm.admin.controller;

import com.ssafy.bidalarm.admin.dto.CollectLogListRequest;
import com.ssafy.bidalarm.admin.dto.CollectLogListResponse;
import com.ssafy.bidalarm.admin.service.AdminCollectLogService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 수집 이력 목록 API (관리자 전용). FR-ADMIN-01.3 */
@RestController
@RequestMapping("/api/admin")
public class CollectLogController {

  private static final String OK_EXAMPLE =
      """
      {"success":true,"data":{"items":[{"id":42,"jobType":"BID","status":"FAILED","rangeStart":"2026-12-03T10:00:00+09:00","rangeEnd":"2026-12-03T12:00:00+09:00","insertedCount":0,"updatedCount":0,"failedCount":0,"retryCount":0,"errorCode":"22","errorMessage":"(예시) 한도 초과","startedAt":"2026-12-03T12:00:03+09:00","finishedAt":"2026-12-03T12:00:05+09:00","durationSeconds":2}],"page":1,"size":20,"totalCount":1},"error":null}
      """;

  private static final String INVALID_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "INVALID_INPUT", "message": "요청 값이 올바르지 않습니다."}}
      """;

  private static final String UNAUTHORIZED_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "UNAUTHORIZED", "message": "로그인이 필요해요"}}
      """;

  private static final String FORBIDDEN_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "FORBIDDEN", "message": "관리자만 볼 수 있어요"}}
      """;

  private final AdminCollectLogService service;

  public CollectLogController(AdminCollectLogService service) {
    this.service = service;
  }

  @Operation(
      summary = "수집 이력 목록 (관리자 전용)",
      description =
          "최신순으로 page(기본 1)·size(기본 20, 1~100)쪽씩 준다."
              + " jobType은 BID·PRE_SPEC·BID_LIMIT, status는 RUNNING·SUCCESS·FAILED만 쓸 수 있고"
              + " 생략하거나 빈 값이면 전체다 (대소문자·공백을 고치지 않는다)."
              + " 순서는 로그인 401 → 탈퇴 401 → 관리자 아님 403 → 값 오류 400이다."
              + " page·size가 숫자가 아니면 누구든 400이다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "수집 이력 한 쪽",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "목록", value = OK_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "page·size 범위 밖이거나 숫자가 아님, jobType·status가 정해진 값이 아님",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "로그인 안 됨, 탈퇴한 회원",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "인증 실패", value = UNAUTHORIZED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "403",
            description = "관리자가 아님",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "관리자 아님", value = FORBIDDEN_EXAMPLE)))
      })
  @GetMapping("/collect-logs")
  public ApiResponse<CollectLogListResponse> list(
      @AuthenticationPrincipal AuthMember authMember, CollectLogListRequest request) {
    return ApiResponse.ok(service.list(authMember.memberId(), request));
  }
}
