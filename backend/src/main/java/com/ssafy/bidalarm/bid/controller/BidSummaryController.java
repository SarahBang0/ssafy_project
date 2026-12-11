package com.ssafy.bidalarm.bid.controller;

import com.ssafy.bidalarm.bid.dto.BidSummaryResponse;
import com.ssafy.bidalarm.bid.service.BidSummaryCreateService;
import com.ssafy.bidalarm.bid.service.BidSummaryReadService;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 공고 3줄 요약 조회(FR-AI-02.5)·만들기 접수(FR-AI-02.7) API. */
@RestController
@RequestMapping("/api/bids")
public class BidSummaryController {

  private static final String OK_EXAMPLE =
      """
      {"success": true, "data": {"bidNoticeNo": "R26BK01736987", "bidNoticeOrd": "001",
       "summary": {"lines": ["첫째 줄", "둘째 줄", "셋째 줄"], "madeAt": "2026-12-08T12:00:00+09:00"}},
       "error": null}
      """;

  private static final String ACCEPTED_EXAMPLE =
      """
      {"success": true, "data": {"bidNoticeNo": "R26BK01736987", "bidNoticeOrd": "001",
       "summary": null}, "error": null}
      """;

  private static final String CONFLICT_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "SUMMARY_NOT_AVAILABLE", "message": "마감되거나 취소된 공고는 요약을 만들지 않습니다"}}
      """;

  private static final String TOO_MANY_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "TOO_MANY_REQUESTS", "message": "잠시 후 다시 요청해 주세요"}}
      """;

  private final BidSummaryReadService service;
  private final BidSummaryCreateService createService;

  public BidSummaryController(
      BidSummaryReadService service, BidSummaryCreateService createService) {
    this.service = service;
    this.createService = createService;
  }

  @GetMapping("/{bidNo}/summary")
  public ApiResponse<BidSummaryResponse> getSummary(@PathVariable String bidNo) {
    return ApiResponse.ok(service.get(bidNo));
  }

  @Operation(
      summary = "공고 3줄 요약 만들기 접수: 최신 차수 요약이 없으면 대기열에 넣는다",
      description =
          "비로그인 공개. 요청 본문 없음. 확인 순서는 400(번호 빈 값·20자 초과), 404(공고 없음), 요약이 이미 있으면 200, 요약 기능이 꺼져 있으면 200(summary null), 취소·마감 지남(마감이 없으면 개찰, 같은 시각 포함)이면 409, 대기열이 가득 차면 429, 아니면 접수해 202(summary null). 만든 요약은 GET으로 나중에 읽는다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "요약이 이미 있거나 기능이 꺼져 있음",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "있음", value = OK_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "202",
            description = "접수됨 (summary null)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "접수", value = ACCEPTED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "409",
            description = "취소되었거나 마감이 지난 공고",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "만들 수 없음", value = CONFLICT_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "429",
            description = "대기열이 가득 참",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "가득 참", value = TOO_MANY_EXAMPLE)))
      })
  @PostMapping("/{bidNo}/summary")
  public ResponseEntity<ApiResponse<BidSummaryResponse>> createSummary(@PathVariable String bidNo) {
    BidSummaryCreateService.Result result = createService.create(bidNo);
    HttpStatus status = result.accepted() ? HttpStatus.ACCEPTED : HttpStatus.OK;
    return ResponseEntity.status(status).body(ApiResponse.ok(result.body()));
  }
}
