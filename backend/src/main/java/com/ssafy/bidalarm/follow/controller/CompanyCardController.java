package com.ssafy.bidalarm.follow.controller;

import com.ssafy.bidalarm.follow.dto.CompanyCard;
import com.ssafy.bidalarm.follow.service.CompanyCardService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 회사 카드 API. FR-FOLLOW-01.9 */
@RestController
@RequestMapping("/api/companies")
public class CompanyCardController {

  private static final String OK_EXAMPLE =
      """
      {"success": true,
       "data": {"companyId": 20, "companyName": "라마바설비", "industry": "설비 공사",
                "regionName": "부산광역시", "scale": "SME", "directProduction": true,
                "licenses": ["기계설비공사업", "철강구조물공사업"],
                "joinedAt": "2026-11-03T10:00:00+09:00",
                "followerCount": 2, "followingCount": 1, "following": false},
       "error": null}
      """;

  private static final String INVALID_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "INVALID_INPUT", "message": "요청 값이 올바르지 않습니다."}}
      """;

  private static final String UNAUTHORIZED_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "UNAUTHORIZED", "message": "로그인이 필요해요"}}
      """;

  private static final String NOT_FOUND_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "COMPANY_NOT_FOUND", "message": "회사를 찾을 수 없어요"}}
      """;

  private final CompanyCardService companyCardService;

  public CompanyCardController(CompanyCardService companyCardService) {
    this.companyCardService = companyCardService;
  }

  @Operation(
      summary = "회사 카드: 다른 회사의 공개 정보와 팔로우 수를 본다",
      description =
          "로그인하지 않아도 볼 수 있다. 로그인했으면 following이 내가 이 회사를 팔로우 중인지(같은 회사 동료는 보지 않음)다."
              + " 업종·지역·규모·직접생산이 비어 있으면 키는 있고 값은 null, 면허가 없으면 licenses는 빈 배열이다."
              + " 사업자번호·회원 정보는 주지 않는다. 만료된 Access는 401, 번호가 숫자 아님·Long 초과 400,"
              + " 없는 회사·활성 회원이 없는 회사 404다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "회사 카드",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "카드", value = OK_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "번호가 숫자가 아니거나 Long을 넘음",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 번호", value = INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "Access가 만료·잘못됨",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "인증 실패", value = UNAUTHORIZED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "없는 회사, 활성 회원이 없는 회사",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없는 회사", value = NOT_FOUND_EXAMPLE)))
      })
  @GetMapping("/{companyId}")
  public ApiResponse<CompanyCard> getCard(
      @PathVariable long companyId, @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(companyCardService.getCard(companyId, member));
  }
}
