package com.ssafy.bidalarm.follow.controller;

import com.ssafy.bidalarm.follow.dto.CompanyReviewsResponse;
import com.ssafy.bidalarm.follow.service.CompanyReviewsService;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 회사 작성 리뷰 API. FR-FOLLOW-01.11 */
@RestController
@RequestMapping("/api/companies")
public class CompanyReviewsController {

  private final CompanyReviewsService companyReviewsService;

  public CompanyReviewsController(CompanyReviewsService companyReviewsService) {
    this.companyReviewsService = companyReviewsService;
  }

  @Operation(
      summary = "회사 작성 리뷰: 그 회사 활성 회원이 쓴 기관 리뷰를 최신순으로 본다",
      description =
          "로그인하지 않아도 볼 수 있다. page 기본 1, size 기본 20(1~100)."
              + " 잘못된 page·size·번호 400, 만료된 Access 401, 없는 회사·활성 회원이 없는 회사 404다.")
  @GetMapping("/{companyId}/reviews")
  public ApiResponse<CompanyReviewsResponse> list(
      @PathVariable long companyId,
      @RequestParam(required = false) Integer page,
      @RequestParam(required = false) Integer size) {
    return ApiResponse.ok(companyReviewsService.list(companyId, page, size));
  }
}
