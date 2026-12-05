package com.ssafy.bidalarm.plan.controller;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.plan.dto.PlanBoardResponse;
import com.ssafy.bidalarm.plan.dto.PlanGiveUpResponse;
import com.ssafy.bidalarm.plan.dto.PlanRestoreResponse;
import com.ssafy.bidalarm.plan.dto.PlanStageRequest;
import com.ssafy.bidalarm.plan.dto.PlanStageResponse;
import com.ssafy.bidalarm.plan.service.PlanBoardService;
import com.ssafy.bidalarm.plan.service.PlanGiveUpService;
import com.ssafy.bidalarm.plan.service.PlanStageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 준비 보드 API. FR-PLAN-01.1·01.4·01.5 */
@RestController
@RequestMapping("/api/plans")
public class PlanController {

  private static final String GIVE_UP_EXAMPLE =
      """
      {"success": true, "data": {"watchId": 7, "gaveUpAt": "2026-12-03T10:00:00+09:00"}, "error": null}
      """;

  private static final String RESTORE_EXAMPLE =
      """
      {"success": true, "data": {"watchId": 7, "stage": "PREP", "gaveUpAt": null}, "error": null}
      """;

  private static final String NOT_FOUND_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "WATCH_NOT_FOUND", "message": "찜을 찾을 수 없습니다."}}
      """;

  private final PlanBoardService planBoardService;

  private final PlanStageService planStageService;

  private final PlanGiveUpService planGiveUpService;

  public PlanController(
      PlanBoardService planBoardService,
      PlanStageService planStageService,
      PlanGiveUpService planGiveUpService) {
    this.planBoardService = planBoardService;
    this.planStageService = planStageService;
    this.planGiveUpService = planGiveUpService;
  }

  @GetMapping
  public ApiResponse<PlanBoardResponse> board(@AuthenticationPrincipal AuthMember authMember) {
    return ApiResponse.ok(planBoardService.board(authMember));
  }

  /** 찜 칸 옮기기. 본문이 없어도 서비스까지 보내 400으로 답한다. FR-PLAN-01.4 */
  @PatchMapping("/{watchId}/stage")
  public ApiResponse<PlanStageResponse> moveStage(
      @AuthenticationPrincipal AuthMember authMember,
      @PathVariable long watchId,
      @RequestBody(required = false) PlanStageRequest request) {
    return ApiResponse.ok(planStageService.moveStage(authMember, watchId, request));
  }

  @Operation(
      summary = "찜 포기: 준비 보드에서 카드 빼기",
      description = "포기 시각을 기록한다. 이미 포기했으면 처음 시각 그대로 200이다. 없거나 다른 회사의 찜은 404다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "포기됨 (이미 포기한 경우도 같다)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "포기", value = GIVE_UP_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "찜이 없음",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없음", value = NOT_FOUND_EXAMPLE)))
      })
  @PostMapping("/{watchId}/give-up")
  public ApiResponse<PlanGiveUpResponse> giveUp(
      @AuthenticationPrincipal AuthMember authMember, @PathVariable long watchId) {
    return ApiResponse.ok(planGiveUpService.giveUp(authMember, watchId));
  }

  @Operation(
      summary = "포기 되돌리기: 원래 칸으로 카드 되살리기",
      description = "포기 시각만 지워 원래 칸으로 돌아간다. 포기하지 않은 찜이어도 200이다. 없거나 다른 회사의 찜은 404다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "되돌려짐 (포기하지 않은 찜도 같다)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "되돌리기", value = RESTORE_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "찜이 없음",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없음", value = NOT_FOUND_EXAMPLE)))
      })
  @DeleteMapping("/{watchId}/give-up")
  public ApiResponse<PlanRestoreResponse> restore(
      @AuthenticationPrincipal AuthMember authMember, @PathVariable long watchId) {
    return ApiResponse.ok(planGiveUpService.restore(authMember, watchId));
  }
}
