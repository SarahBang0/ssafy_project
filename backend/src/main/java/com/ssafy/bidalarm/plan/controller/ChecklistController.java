package com.ssafy.bidalarm.plan.controller;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.plan.dto.ChecklistResponse;
import com.ssafy.bidalarm.plan.service.ChecklistService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 준비 체크리스트 API. FR-PLAN-02.1 */
@RestController
@RequestMapping("/api/plans")
public class ChecklistController {

  private static final String LIST_EXAMPLE =
      """
      {"success": true,
       "data": {"items": [
         {"itemId": 5, "title": "서류 확인", "done": true, "sortOrder": 1},
         {"itemId": 4, "title": "투찰", "done": false, "sortOrder": 2}
       ]},
       "error": null}
      """;

  private static final String WATCH_NOT_FOUND_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "WATCH_NOT_FOUND", "message": "찜을 찾을 수 없습니다."}}
      """;

  private static final String INVALID_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "INVALID_INPUT", "message": "요청 값이 올바르지 않습니다."}}
      """;

  private final ChecklistService checklistService;

  public ChecklistController(ChecklistService checklistService) {
    this.checklistService = checklistService;
  }

  @Operation(
      summary = "찜의 준비 체크리스트 조회",
      description =
          "우리 회사의 찜 하나에 달린 체크리스트 항목을 sortOrder 오름차순(같으면 itemId 오름차순)으로 준다."
              + " 항목이 없으면 items는 빈 배열이고, 포기한 찜도 조회된다."
              + " 없는 찜이거나 다른 회사의 찜이면 404, watchId가 숫자가 아니면 400이다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "체크리스트 (없으면 items 빈 배열)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "목록", value = LIST_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "watchId가 숫자가 아님",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "없는 찜이거나 다른 회사의 찜",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "찜 없음", value = WATCH_NOT_FOUND_EXAMPLE)))
      })
  @GetMapping("/{watchId}/checklist")
  public ApiResponse<ChecklistResponse> list(
      @AuthenticationPrincipal AuthMember authMember, @PathVariable long watchId) {
    return ApiResponse.ok(checklistService.list(authMember, watchId));
  }
}
