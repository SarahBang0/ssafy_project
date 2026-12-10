package com.ssafy.bidalarm.match.controller;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.match.dto.RecommendedBidRequest;
import com.ssafy.bidalarm.match.dto.RecommendedBidResponse;
import com.ssafy.bidalarm.match.service.RecommendedBidService;
import com.ssafy.bidalarm.watch.service.WatchedBidMarker;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 맞춤 공고 목록 API. FR-MATCH-01.5·01.9·01.19 */
@RestController
@RequestMapping("/api/bids")
public class RecommendedBidController {

  private static final String OK_EXAMPLE =
      """
      {"success": true,
       "data": {
         "items": [{"bidNoticeNo": "R26BK01736987", "bidNoticeOrd": "001",
                    "title": "국세청 AI 시스템 구축 ISMP 수립", "demandAgencyName": "국세청",
                    "estimatedPrice": 1401818182, "budgetAmount": 1553562760,
                    "closeAt": "2026-11-11T10:00:00+09:00", "noticeKind": "변경공고",
                    "isNegotiation": true, "watched": false, "score": 2,
                    "matchedKeywords": ["AI"], "matchedCategory": "소프트웨어개발"}],
         "page": 1, "size": 20, "totalCount": 1,
         "closingThisWeekCount": 1,
         "collectedAt": "2026-11-10T09:00:00+09:00"},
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

  private final RecommendedBidService recommendedBidService;
  private final WatchedBidMarker watchedBidMarker;

  public RecommendedBidController(
      RecommendedBidService recommendedBidService, WatchedBidMarker watchedBidMarker) {
    this.recommendedBidService = recommendedBidService;
    this.watchedBidMarker = watchedBidMarker;
  }

  @Operation(
      summary = "맞춤 공고 목록: 회사 조건에 맞는 공고",
      description =
          "로그인 필요. 회사 조건(협상·예산·제외 키워드)에 맞는 공고를, 관심 키워드나 분류를 저장했으면 그중 하나라도 맞는 공고만 점수(맞은 키워드 수 + 분류 일치) 높은 순(기본)·마감 임박순(sort=closeAt)·금액 높은순(sort=price)으로. 기본 1쪽 20건. 잘못된 값은 400, 토큰이 없으면 401.",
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
            description = "page·size 범위, sort 값, 숫자 형식",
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
  public ApiResponse<RecommendedBidResponse> recommend(
      @Valid RecommendedBidRequest request, @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(
        watchedBidMarker.mark(
            member,
            recommendedBidService.recommend(
                member,
                request.sortOrDefault(),
                request.pageOrDefault(),
                request.sizeOrDefault())));
  }
}
