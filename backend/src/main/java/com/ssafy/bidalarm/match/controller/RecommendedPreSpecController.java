package com.ssafy.bidalarm.match.controller;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.match.dto.RecommendedPreSpecRequest;
import com.ssafy.bidalarm.match.dto.RecommendedPreSpecResponse;
import com.ssafy.bidalarm.match.service.RecommendedPreSpecService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 맞춤 사전규격 목록 API. FR-MATCH-01.8·01.20 */
@RestController
@RequestMapping("/api/pre-specs")
public class RecommendedPreSpecController {

  private static final String OK_EXAMPLE =
      """
      {"success": true,
       "data": {
         "items": [{"preSpecNo": "R26BD00271678",
                    "title": "강원대학교 기초교양 보충 교과목 원격수업 콘텐츠 제작",
                    "demandAgencyName": "강원대학교", "budgetAmount": 144000000,
                    "opinionCloseAt": "2026-09-10T23:59:00+09:00",
                    "registeredAt": "2026-09-07T08:18:50+09:00",
                    "attachmentUrl": "https://www.g2b.go.kr/pn/pnz/pnza/UntyAtchFile/downloadFile.do?bfSpecRegNo=R26BD00271678&fileType=BFDTL&fileSeq=1",
                    "watched": false, "matchedKeywords": ["콘텐츠"]}],
         "page": 1, "size": 20, "totalCount": 1,
         "collectedAt": "2026-09-07T10:00:00+09:00"},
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

  private final RecommendedPreSpecService recommendedPreSpecService;

  public RecommendedPreSpecController(RecommendedPreSpecService recommendedPreSpecService) {
    this.recommendedPreSpecService = recommendedPreSpecService;
  }

  @Operation(
      summary = "맞춤 사전규격 목록: 본공고가 나오기 전 사전규격",
      description =
          "로그인 필요. 회사 조건(제외 키워드·예산)에 맞는 본공고가 나오기 전 사전규격을, 관심 키워드를 저장했으면 사업명에 하나라도 맞는 것만 많이 맞는 순으로(sort: score 기본·latest·closeAt·price, 그 밖은 400). 각 항목의 matchedKeywords는 맞은 관심 키워드(저장한 글자 그대로·저장 순서, 없으면 []). 기본 1쪽 20건. 잘못된 값은 400, 토큰이 없으면 401.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "성공",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "목록", value = OK_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "sort·page·size 범위, 숫자 형식",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "로그인 필요",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "로그인 필요", value = UNAUTHORIZED_EXAMPLE)))
      })
  @GetMapping("/recommended")
  public ApiResponse<RecommendedPreSpecResponse> recommend(
      @Valid RecommendedPreSpecRequest request, @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(
        recommendedPreSpecService.recommend(
            member, request.sortOrDefault(), request.pageOrDefault(), request.sizeOrDefault()));
  }
}
