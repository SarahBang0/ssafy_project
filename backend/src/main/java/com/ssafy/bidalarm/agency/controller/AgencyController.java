package com.ssafy.bidalarm.agency.controller;

import com.ssafy.bidalarm.agency.dto.AgencyDetail;
import com.ssafy.bidalarm.agency.dto.ParticipationRequest;
import com.ssafy.bidalarm.agency.service.AgencyReviewService;
import com.ssafy.bidalarm.agency.service.AgencyService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.watch.service.WatchedBidMarker;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 기관 상세 API. FR-REVIEW-01.2 */
@RestController
@RequestMapping("/api/agencies")
public class AgencyController {

  private static final String OK_EXAMPLE =
      """
      {"success": true,
       "data": {"agencyCode": "1230000", "agencyName": "국세청",
                "reviewSummary": {"reviewCount": 3, "verifiedCount": 3, "companyCount": 2,
                  "averages": {"change": 4.0, "payment": 3.0, "communication": 3.0, "overall": 3.3},
                  "distributions": {
                    "change": {"1": 1, "2": 0, "3": 0, "4": 0, "5": 2},
                    "payment": {"1": 0, "2": 0, "3": 3, "4": 0, "5": 0},
                    "communication": {"1": 0, "2": 0, "3": 3, "4": 0, "5": 0}}},
                "openBids": {"items": [{"bidNoticeNo": "R26BK00000001", "bidNoticeOrd": "000",
                  "title": "청사 보수 공사", "demandAgencyName": "국세청", "estimatedPrice": 100000000,
                  "budgetAmount": 110000000, "closeAt": "2026-12-07T10:00:00+09:00",
                  "noticeKind": "일반공고", "isNegotiation": false, "watched": false}],
                  "totalCount": 1},
                "recentBids": {"items": [], "totalCount": 0},
                "recentYearBidCount": 0,
                "collectedAt": "2026-12-07T10:00:00+09:00",
                "following": false},
       "error": null}
      """;

  private static final String NOT_FOUND_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "AGENCY_NOT_FOUND", "message": "기관을 찾을 수 없어요"}}
      """;

  private final AgencyService agencyService;

  private final WatchedBidMarker watchedBidMarker;

  private final AgencyReviewService agencyReviewService;

  public AgencyController(
      AgencyService agencyService,
      WatchedBidMarker watchedBidMarker,
      AgencyReviewService agencyReviewService) {
    this.agencyService = agencyService;
    this.watchedBidMarker = watchedBidMarker;
    this.agencyReviewService = agencyReviewService;
  }

  @Operation(
      summary = "기관 상세: 기관 코드로 코드·이름, 리뷰 요약, 진행 중·최근 공고 조회",
      description =
          "로그인 없이 부른다. 코드는 받은 글자 그대로(대소문자·공백 구분) 찾고, 없으면 404."
              + " openBids(마감 전, 마감 가까운 순)·recentBids(마감 지난 것 포함, 최신순)는 각 최대 10개와 전체 건수(totalCount)다."
              + " reviewSummary는 리뷰 요약 API(/api/agencies/{agencyCode}/reviews/summary)의 data와 같다."
              + " 로그인하면(Authorization 헤더) 카드의 watched가 그 회사의 찜 여부다."
              + " following은 내가 이 기관을 팔로우 중인지(같은 회사 동료는 보지 않음, 비로그인·탈퇴 회원은 false)다."
              + " collectedAt은 공고 수집 마지막 성공 시각(검색·상세와 같음), 기록이 없으면 null.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "성공",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "상세", value = OK_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "기관 없음",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없음", value = NOT_FOUND_EXAMPLE)))
      })
  @GetMapping("/{code}")
  public ApiResponse<AgencyDetail> getDetail(
      @PathVariable String code, @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(watchedBidMarker.mark(member, agencyService.getDetail(code, member)));
  }

  /** FR-REVIEW-04.4 고를 공고 목록. */
  @Operation(
      summary = "참가 확인할 공고 목록 (FR-REVIEW-04.4)",
      description =
          "로그인 필요. 이 기관(최신 차수 수요기관)의 개찰 끝난 공고(취소 제외, 개찰 시각 ≤ 지금) 최근 개찰순 최대 20개."
              + " verified는 우리 회사가 이미 참가를 확인한 공고. 조달청을 부르지 않는다. 없는 기관 404, 탈퇴 회원 401.")
  @GetMapping("/{agencyCode}/participation-candidates")
  public ApiResponse<java.util.Map<String, Object>> participationCandidates(
      @PathVariable String agencyCode, @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(
        Map.of("items", agencyReviewService.participationCandidates(member, agencyCode)));
  }

  /** FR-REVIEW-04.5 참가 확인. */
  @Operation(
      summary = "입찰 참가 확인 (FR-REVIEW-04.5, D-106)",
      description =
          "로그인 필요. 본문 { bidNo }. 조달청 개찰결과의 투찰 업체 사업자번호에 우리 회사 번호가 있으면 회사 참가 이력을 저장하고"
              + " 200 { verified: true }, 없으면 200 { verified: false }(저장 안 함). 이미 확인한 공고는 조달청을 부르지 않고 true."
              + " 고를 수 없는 공고·형식 오류 400 INVALID_INPUT, 회사에 번호 없음 409 BUSINESS_NO_REQUIRED,"
              + " 조달청 실패 503 G2B_UNAVAILABLE, 없는 기관 404, 탈퇴 회원 401.")
  @PostMapping("/{agencyCode}/participations")
  public ApiResponse<Map<String, Object>> verifyParticipation(
      @PathVariable String agencyCode,
      @RequestBody ParticipationRequest request,
      @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(
        Map.of("verified", agencyReviewService.verifyParticipation(member, agencyCode, request)));
  }
}
