package com.ssafy.bidalarm.bid.controller;

import com.ssafy.bidalarm.bid.dto.BidSearchRequest;
import com.ssafy.bidalarm.bid.dto.BidSearchResponse;
import com.ssafy.bidalarm.bid.service.BidSearchService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.watch.service.WatchedBidMarker;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 공고 검색 API. FR-BID-02.7 */
@RestController
@RequestMapping("/api/bids")
public class BidSearchController {

  private static final String OK_EXAMPLE =
      """
      {"success": true,
       "data": {
         "items": [{"bidNoticeNo": "R26BK01736987", "bidNoticeOrd": "001",
                    "title": "국세청 AI 시스템 구축 ISMP 수립", "demandAgencyName": "국세청",
                    "estimatedPrice": 1401818182, "budgetAmount": 1553562760,
                    "closeAt": "2026-11-11T10:00:00+09:00", "noticeKind": "변경공고",
                    "isNegotiation": true, "watched": false}],
         "page": 1, "size": 20, "totalCount": 1,
         "collectedAt": "2026-11-10T09:00:00+09:00"},
       "error": null}
      """;

  private static final String INVALID_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "INVALID_INPUT", "message": "요청 값이 올바르지 않습니다."}}
      """;

  private final BidSearchService bidSearchService;
  private final WatchedBidMarker watchedBidMarker;

  public BidSearchController(BidSearchService bidSearchService, WatchedBidMarker watchedBidMarker) {
    this.bidSearchService = bidSearchService;
    this.watchedBidMarker = watchedBidMarker;
  }

  @Operation(
      summary = "공고 검색: 조건으로 공고 목록 조회",
      description =
          "로그인 없이 부른다. 조건은 모두 선택이며 서로 AND. 기본은 마감 전 공고만, 최신순, 1쪽 20건. 잘못된 값은 400."
              + " 로그인하면(Authorization 헤더) 카드의 watched가 그 회사의 찜 여부다.",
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
            description = "page·size 범위, 금액·마감일 범위 뒤집힘, 날짜·숫자·불리언 형식, 정렬 값, 100자 초과 등",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE)))
      })
  @GetMapping
  public ApiResponse<BidSearchResponse> search(
      @Valid BidSearchRequest request, @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(
        watchedBidMarker.mark(member, bidSearchService.search(request.toCondition())));
  }
}
