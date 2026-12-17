package com.ssafy.bidalarm.bid.controller;

import com.ssafy.bidalarm.bid.dto.BidOpeningResponse;
import com.ssafy.bidalarm.bid.service.BidOpeningService;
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

/** 개찰 결과 조회 API (FR-BID-07.4). */
@RestController
@RequestMapping("/api/bids")
public class BidOpeningController {

  private static final String OK_EXAMPLE =
      """
      {"success": true, "data": {"bidNo": "R26BK01743600", "status": "OK",
       "fetchedAt": "2026-12-14T11:20:00+09:00", "totalCount": 1,
       "firstPlace": {"companyName": "동우바이오(주)", "bidAmount": 154100, "bidRate": 88.201, "mine": false},
       "rows": [{"rank": 1, "companyName": "동우바이오(주)", "bidAmount": 154100, "bidRate": 88.201,
                 "remark": null, "mine": false}]}, "error": null}
      """;

  private static final String EMPTY_EXAMPLE =
      """
      {"success": true, "data": {"bidNo": "R26BK01743600", "status": "EMPTY",
       "fetchedAt": "2026-12-14T11:20:00+09:00", "totalCount": 0, "firstPlace": null, "rows": []},
       "error": null}
      """;

  private static final String NOT_OPENED_EXAMPLE =
      """
      {"success": true, "data": {"bidNo": "R26BK01743600", "status": "NOT_OPENED",
       "fetchedAt": null, "totalCount": 0, "firstPlace": null, "rows": []}, "error": null}
      """;

  private static final String NOT_FOUND_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "BID_NOT_FOUND", "message": "공고를 찾을 수 없어요"}}
      """;

  private static final String UNAVAILABLE_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "G2B_UNAVAILABLE", "message": "조달청에 연결하지 못했어요. 잠시 후 다시 시도해 주세요"}}
      """;

  private final BidOpeningService service;

  public BidOpeningController(BidOpeningService service) {
    this.service = service;
  }

  @Operation(
      summary = "공고 개찰 결과: 순위표와 1순위 요약",
      description =
          "비로그인 공개(선택 인증: 잘못된·만료된 Access는 401). 상태는 OK·EMPTY(개찰 후 0건)·NOT_OPENED(개찰 전)·CANCELED(취소). 로그인하면 회사 사업자번호와 같은 줄만 mine=true. 사업자번호는 응답에 없다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "개찰 결과",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = {
                      @ExampleObject(name = "OK", value = OK_EXAMPLE),
                      @ExampleObject(name = "EMPTY", value = EMPTY_EXAMPLE),
                      @ExampleObject(name = "NOT_OPENED", value = NOT_OPENED_EXAMPLE)
                    })),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "공고 없음",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없음", value = NOT_FOUND_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "503",
            description = "조달청 호출 실패",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "조달청 실패", value = UNAVAILABLE_EXAMPLE)))
      })
  @GetMapping("/{bidNo}/opening-result")
  public ApiResponse<BidOpeningResponse> get(
      @PathVariable String bidNo, @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(service.get(bidNo, member));
  }
}
