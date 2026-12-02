package com.ssafy.bidalarm.company.controller;

import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.company.dto.CompanyConditionsRequest;
import com.ssafy.bidalarm.company.dto.CompanyProfile;
import com.ssafy.bidalarm.company.service.CompanyConditionService;
import com.ssafy.bidalarm.company.service.CompanyProfileService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 회사 프로필·조건 API. FR-USER-03.2·04.1 */
@RestController
@RequestMapping("/api/companies")
public class CompanyController {

  private final CompanyConditionService conditionService;
  private final CompanyProfileService profileService;

  public CompanyController(
      CompanyConditionService conditionService, CompanyProfileService profileService) {
    this.conditionService = conditionService;
    this.profileService = profileService;
  }

  @GetMapping("/me")
  public ApiResponse<CompanyProfile> profile(@AuthenticationPrincipal AuthMember authMember) {
    return ApiResponse.ok(profileService.getProfile(authMember.memberId()));
  }

  @GetMapping("/me/conditions")
  public ApiResponse<CompanyConditions> conditions(@AuthenticationPrincipal AuthMember authMember) {
    return ApiResponse.ok(conditionService.getConditions(authMember.memberId()));
  }

  @PutMapping("/me/conditions")
  public ApiResponse<CompanyConditions> saveConditions(
      @AuthenticationPrincipal AuthMember authMember,
      @RequestBody(required = false) CompanyConditionsRequest request) {
    return ApiResponse.ok(conditionService.saveConditions(authMember.memberId(), request));
  }
}
