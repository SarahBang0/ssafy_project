package com.ssafy.bidalarm.plan.controller;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.plan.dto.PlanBoardResponse;
import com.ssafy.bidalarm.plan.service.PlanBoardService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 준비 보드 API. FR-PLAN-01.1 */
@RestController
@RequestMapping("/api/plans")
public class PlanController {

  private final PlanBoardService planBoardService;

  public PlanController(PlanBoardService planBoardService) {
    this.planBoardService = planBoardService;
  }

  @GetMapping
  public ApiResponse<PlanBoardResponse> board(@AuthenticationPrincipal AuthMember authMember) {
    return ApiResponse.ok(planBoardService.board(authMember));
  }
}
