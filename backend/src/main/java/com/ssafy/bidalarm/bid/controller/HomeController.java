package com.ssafy.bidalarm.bid.controller;

import com.ssafy.bidalarm.bid.dto.HomeResponse;
import com.ssafy.bidalarm.bid.service.HomeService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.watch.service.WatchedBidMarker;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 홈 화면 API. FR-BID-01.5 */
@RestController
@RequestMapping("/api/home")
public class HomeController {

  private static final String HOME_EXAMPLE =
      """
      {"success": true,
       "data": {
         "collectedAt": "2026-12-03T10:00:00+09:00",
         "closingSoon": {"totalCount": 23, "items": [
           {"bidNoticeNo": "R26BK01774687", "bidNoticeOrd": "002", "title": "통합 유지관리 용역",
            "demandAgencyName": "국세청", "estimatedPrice": 120000000, "budgetAmount": 132000000,
            "closeAt": "2026-12-03T17:00:00+09:00", "noticeKind": "변경공고",
            "isNegotiation": true, "watched": false}]},
         "today": {"totalCount": 48, "items": [
           {"bidNoticeNo": "R26BK01773383", "bidNoticeOrd": "000", "title": "홈페이지 구축",
            "demandAgencyName": null, "estimatedPrice": null, "budgetAmount": 50000000,
            "closeAt": null, "noticeKind": "등록공고",
            "isNegotiation": false, "watched": false}],
          "fields": [{"name": "정보시스템개발서비스", "count": 12, "items": [
           {"bidNoticeNo": "R26BK01773383", "bidNoticeOrd": "000", "title": "홈페이지 구축",
            "demandAgencyName": null, "estimatedPrice": null, "budgetAmount": 50000000,
            "closeAt": null, "noticeKind": "등록공고",
            "isNegotiation": false, "watched": false}]}]}},
       "error": null}
      """;

  private final HomeService homeService;
  private final WatchedBidMarker watchedBidMarker;

  public HomeController(HomeService homeService, WatchedBidMarker watchedBidMarker) {
    this.homeService = homeService;
    this.watchedBidMarker = watchedBidMarker;
  }

  @Operation(
      summary = "홈 화면: 마감 임박(D-3)·오늘 올라온 공고·수집 기준 시각",
      description =
          "로그인 없이 부른다. 구역마다 카드 최대 6개 + 전체 건수. 수집 기록이 없으면 collectedAt은 null (D-51)."
              + " 로그인하면(Authorization 헤더) 카드의 watched가 그 회사의 찜 여부다."
              + " today.fields는 오늘 건수 많은 중분류 최대 3개와 분야별 최신 공고 5개다.",
      responses =
          @io.swagger.v3.oas.annotations.responses.ApiResponse(
              responseCode = "200",
              description = "성공",
              content =
                  @Content(
                      mediaType = "application/json",
                      examples = @ExampleObject(name = "홈", value = HOME_EXAMPLE))))
  @GetMapping
  public ApiResponse<HomeResponse> getHome(@AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(watchedBidMarker.mark(member, homeService.getHome()));
  }
}
