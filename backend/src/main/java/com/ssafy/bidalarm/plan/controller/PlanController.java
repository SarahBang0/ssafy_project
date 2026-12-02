package com.ssafy.bidalarm.plan.controller;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.plan.dto.PlanBoardResponse;
import com.ssafy.bidalarm.plan.dto.PlanStageRequest;
import com.ssafy.bidalarm.plan.dto.PlanStageResponse;
import com.ssafy.bidalarm.plan.service.PlanBoardService;
import com.ssafy.bidalarm.plan.service.PlanStageService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 준비 보드 API. FR-PLAN-01.1·01.4 */
@RestController
@RequestMapping("/api/plans")
public class PlanController {

  private final PlanBoardService planBoardService;

  private final PlanStageService planStageService;

  public PlanController(PlanBoardService planBoardService, PlanStageService planStageService) {
    this.planBoardService = planBoardService;
    this.planStageService = planStageService;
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
}
