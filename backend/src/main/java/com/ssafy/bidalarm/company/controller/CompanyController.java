package com.ssafy.bidalarm.company.controller;

import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.company.service.CompanyConditionService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 회사 조건 API. FR-USER-04.1 */
@RestController
@RequestMapping("/api/companies")
public class CompanyController {

  private final CompanyConditionService conditionService;

  public CompanyController(CompanyConditionService conditionService) {
    this.conditionService = conditionService;
  }

  @GetMapping("/me/conditions")
  public ApiResponse<CompanyConditions> conditions(@AuthenticationPrincipal AuthMember authMember) {
    return ApiResponse.ok(conditionService.getConditions(authMember.memberId()));
  }
}
