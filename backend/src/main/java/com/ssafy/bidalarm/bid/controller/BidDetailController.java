package com.ssafy.bidalarm.bid.controller;

import com.ssafy.bidalarm.bid.dto.BidDetail;
import com.ssafy.bidalarm.bid.service.BidDetailService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.watch.service.WatchedBidMarker;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 공고 상세 API. FR-BID-03.4 */
@RestController
@RequestMapping("/api/bids")
public class BidDetailController {

  private static final String OK_EXAMPLE =
      """
      {"success": true,
       "data": {
         "bidNoticeNo": "R26BK01736987", "bidNoticeOrd": "001",
         "title": "국세청 AI 시스템 구축 ISMP 수립", "status": "ACTIVE", "noticeKind": "변경공고",
         "demandAgencyName": "국세청", "noticeAgencyName": "조달청",
         "estimatedPrice": 1401818182, "budgetAmount": 1553562760,
         "closeAt": "2026-11-11T10:00:00+09:00", "openAt": "2026-11-11T11:00:00+09:00",
         "contractMethod": "일반경쟁",
         "awardMethodName": "협상에의한계약-협상에 의한 낙찰자 결정(SW사업)",
         "isNegotiation": true,
         "detailUrl": "https://www.g2b.go.kr/link/PNPE027_01/single/?bidPbancNo=R26BK01736987&bidPbancOrd=001",
         "attachments": [{"fileName": "공고서.hwp", "url": "https://..."}],
         "collectedAt": "2026-11-10T09:00:00+09:00",
         "watched": true, "memo": null, "watchId": 37,
         "preSpecNo": "R26BD00271850", "preSpecLeadDays": 14},
       "error": null}
      """;

  private static final String NOT_FOUND_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "BID_NOT_FOUND", "message": "공고를 찾을 수 없습니다."}}
      """;

  private static final String INVALID_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "INVALID_INPUT", "message": "요청 값이 올바르지 않습니다."}}
      """;

  private final BidDetailService bidDetailService;
  private final WatchedBidMarker watchedBidMarker;

  public BidDetailController(BidDetailService bidDetailService, WatchedBidMarker watchedBidMarker) {
    this.bidDetailService = bidDetailService;
    this.watchedBidMarker = watchedBidMarker;
  }

  @Operation(
      summary = "공고 상세: 공고번호로 최신 차수 상세 조회",
      description =
          "로그인 없이 부른다. 공고번호 앞뒤 공백 정리와 대문자 변환은 서버가 한다. 최신 차수를 돌려주고, 취소·마감 지난 공고도 나온다. 로그인하면(Authorization 헤더) watched·memo·watchId가 그 회사의 찜 여부·메모·찜 번호다.",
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
            description = "공고 없음",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없음", value = NOT_FOUND_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "공고번호가 빈 값 등 잘못됨",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE)))
      })
  @GetMapping("/{bidNo}")
  public ApiResponse<BidDetail> getDetail(
      @PathVariable String bidNo, @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(watchedBidMarker.mark(member, bidDetailService.getDetail(bidNo)));
  }
}
