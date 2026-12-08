package com.ssafy.bidalarm.follow.controller;

import com.ssafy.bidalarm.follow.dto.CompanyPostsResponse;
import com.ssafy.bidalarm.follow.service.CompanyPostsService;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 회사 작성 글 API. FR-FOLLOW-01.10 */
@RestController
@RequestMapping("/api/companies")
public class CompanyPostsController {

  private final CompanyPostsService companyPostsService;

  public CompanyPostsController(CompanyPostsService companyPostsService) {
    this.companyPostsService = companyPostsService;
  }

  @Operation(
      summary = "회사 작성 글: 그 회사 활성 회원이 쓴 글을 최신순으로 본다",
      description =
          "로그인하지 않아도 볼 수 있다. page 기본 1, size 기본 20(1~100). sort는 무시한다."
              + " 잘못된 page·size·번호 400, 만료된 Access 401, 없는 회사·활성 회원이 없는 회사 404다.")
  @GetMapping("/{companyId}/posts")
  public ApiResponse<CompanyPostsResponse> list(
      @PathVariable long companyId,
      @RequestParam(required = false) Integer page,
      @RequestParam(required = false) Integer size) {
    return ApiResponse.ok(companyPostsService.list(companyId, page, size));
  }
}
