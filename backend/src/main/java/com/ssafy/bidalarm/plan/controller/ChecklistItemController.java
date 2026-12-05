package com.ssafy.bidalarm.plan.controller;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.plan.dto.ChecklistItemResponse;
import com.ssafy.bidalarm.plan.dto.ChecklistUpdateRequest;
import com.ssafy.bidalarm.plan.service.ChecklistService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 체크리스트 항목 API. FR-PLAN-02.3·02.4 */
@RestController
@RequestMapping("/api/checklist-items")
public class ChecklistItemController {

  private static final String UPDATE_EXAMPLE =
      """
      {"success": true,
       "data": {"itemId": 9, "title": "참가자격 다시 확인", "done": true, "sortOrder": 5},
       "error": null}
      """;

  private static final String DELETE_EXAMPLE =
      """
      {"success": true, "data": null, "error": null}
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

  public ChecklistItemController(ChecklistService checklistService) {
    this.checklistService = checklistService;
  }

  @Operation(
      summary = "체크리스트 항목 수정",
      description =
          "우리 회사 찜의 항목 하나를 바꾼다. title(앞뒤 공백을 지우고 저장, 비었거나 100자 초과면 400)과 done 중 보낸 값만 바뀐다."
              + " 둘 다 없으면 400이고, 같은 값을 다시 보내도 200이다. 포기한 찜의 항목도 수정된다."
              + " 없는 항목이거나 다른 회사의 항목이면 404, itemId가 숫자가 아니면 400이다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "수정된 항목",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "수정됨", value = UPDATE_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "title·done 둘 다 없음, 값 형식이 틀림, 또는 itemId가 숫자가 아님",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "없는 항목이거나 다른 회사의 항목",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "항목 없음", value = WATCH_NOT_FOUND_EXAMPLE)))
      })
  @PatchMapping("/{itemId}")
  public ApiResponse<ChecklistItemResponse> update(
      @AuthenticationPrincipal AuthMember authMember,
      @PathVariable long itemId,
      @RequestBody ChecklistUpdateRequest request) {
    return ApiResponse.ok(checklistService.update(authMember, itemId, request));
  }

  @Operation(
      summary = "체크리스트 항목 삭제",
      description =
          "우리 회사 찜의 항목 하나를 지운다. 남은 항목의 sortOrder는 그대로고, 포기한 찜의 항목도 지워진다."
              + " 없는 항목이거나 다른 회사의 항목이거나 이미 지운 항목이면 404, itemId가 숫자가 아니면 400이다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "삭제됨 (data는 null)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "삭제됨", value = DELETE_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "itemId가 숫자가 아님",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "없는 항목이거나 다른 회사의 항목",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "항목 없음", value = WATCH_NOT_FOUND_EXAMPLE)))
      })
  @DeleteMapping("/{itemId}")
  public ApiResponse<Void> delete(
      @AuthenticationPrincipal AuthMember authMember, @PathVariable long itemId) {
    checklistService.delete(authMember, itemId);
    return ApiResponse.ok(null);
  }
}
