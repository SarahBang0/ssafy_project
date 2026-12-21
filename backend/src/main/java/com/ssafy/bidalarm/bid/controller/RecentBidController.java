package com.ssafy.bidalarm.bid.controller;

import com.ssafy.bidalarm.bid.dto.RecentBidListResponse;
import com.ssafy.bidalarm.bid.service.RecentBidListService;
import com.ssafy.bidalarm.bid.service.RecentBidService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 최근 본 공고 기록·목록 API. FR-BID-08.1·08.2 */
@RestController
@RequestMapping("/api/members/me/recent-bids")
public class RecentBidController {

  private static final String RECORD_OK_EXAMPLE =
      """
      {"success": true, "data": null, "error": null}
      """;

  private static final String LIST_OK_EXAMPLE =
      """
      {"success": true, "data": {"items": [
        {"bid": {"bidNoticeNo": "R26BK01736987", "bidNoticeOrd": "000", "title": "OO시 도로 보수 공사",
                 "demandAgencyName": "OO시", "estimatedPrice": 50000000, "budgetAmount": null,
                 "closeAt": "2026-12-24T18:00:00+09:00", "noticeKind": "일반공고",
                 "isNegotiation": false, "watched": false},
         "closed": false, "canceled": false}],
       "collectedAt": "2026-12-21T09:00:00+09:00"}, "error": null}
      """;

  private static final String UNAUTHORIZED_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "UNAUTHORIZED", "message": "로그인이 필요해요"}}
      """;

  private static final String NOT_FOUND_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "BID_NOT_FOUND", "message": "공고를 찾을 수 없어요"}}
      """;

  private final RecentBidService recentBidService;
  private final RecentBidListService recentBidListService;

  public RecentBidController(
      RecentBidService recentBidService, RecentBidListService recentBidListService) {
    this.recentBidService = recentBidService;
    this.recentBidListService = recentBidListService;
  }

  @Operation(
      summary = "최근 본 공고 기록: 로그인한 회원이 본 공고를 남긴다",
      description =
          "Access 필요. 이미 본 공고면 본 시각만 바뀐다. 회원당 3개를 넘으면 오래된 것부터 지운다."
              + " 마감·취소된 공고도 기록한다. 확인 순서는 401, 400, 404다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "기록됨 (처음·다시 모두 data null)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "기록", value = RECORD_OK_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "로그인하지 않았거나 Access가 만료·잘못됨, 탈퇴한 회원",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "로그인 필요", value = UNAUTHORIZED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "없는 공고",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없는 공고", value = NOT_FOUND_EXAMPLE)))
      })
  @PostMapping("/{bidNo}")
  public ApiResponse<Void> record(
      @PathVariable String bidNo, @AuthenticationPrincipal AuthMember member) {
    recentBidService.record(member.memberId(), bidNo);
    return ApiResponse.ok(null);
  }

  @Operation(
      summary = "최근 본 공고 목록: 내가 최근 본 공고 3개",
      description = "Access 필요. 최근 본 순서로 최대 3개, 없으면 빈 items. 항목은 찜 목록처럼 bid·closed·canceled다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "최근 본 공고 목록",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "목록", value = LIST_OK_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "로그인하지 않았거나 Access가 만료·잘못됨, 탈퇴한 회원",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "로그인 필요", value = UNAUTHORIZED_EXAMPLE)))
      })
  @GetMapping
  public ApiResponse<RecentBidListResponse> list(@AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(recentBidListService.list(member));
  }
}
