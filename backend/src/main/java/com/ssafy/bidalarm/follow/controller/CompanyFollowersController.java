package com.ssafy.bidalarm.follow.controller;

import com.ssafy.bidalarm.follow.dto.CompanyFollowersResponse;
import com.ssafy.bidalarm.follow.service.CompanyFollowersService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 회사 팔로워 목록 API. FR-FOLLOW-01.12 */
@RestController
@RequestMapping("/api/companies")
public class CompanyFollowersController {

  private final CompanyFollowersService companyFollowersService;

  public CompanyFollowersController(CompanyFollowersService companyFollowersService) {
    this.companyFollowersService = companyFollowersService;
  }

  @Operation(
      summary = "회사 팔로워: 이 회사를 팔로우한 회사들을 회사 단위로 본다",
      description =
          "로그인하지 않아도 볼 수 있다. page 기본 1, size 기본 20(1~100), sort는 recent(기본)·oldest·name."
              + " following은 내가 그 회사를 팔로우 중인지(비로그인은 false)다."
              + " 잘못된 page·size·sort·번호 400, 만료된 Access 401, 없는 회사·활성 회원이 없는 회사 404다.")
  @GetMapping("/{companyId}/followers")
  public ApiResponse<CompanyFollowersResponse> list(
      @PathVariable long companyId,
      @RequestParam(required = false) Integer page,
      @RequestParam(required = false) Integer size,
      @RequestParam(required = false) String sort,
      @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(companyFollowersService.list(companyId, page, size, sort, member));
  }
}
