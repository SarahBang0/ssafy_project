package com.ssafy.bidalarm.bid.controller;

import com.ssafy.bidalarm.ai.dto.AiQuestionCreated;
import com.ssafy.bidalarm.bid.dto.BidQualificationResponse;
import com.ssafy.bidalarm.bid.service.BidQualificationExplainService;
import com.ssafy.bidalarm.bid.service.BidQualificationService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 공고 참가 자격 판정 API. FR-BID-06.4 */
@RestController
@RequestMapping("/api/bids")
public class BidQualificationController {

  private static final String OK_EXAMPLE =
      """
      {"success": true,
       "data": {
         "bidNoticeNo": "R26BK01773383", "bidNoticeOrd": "000", "canceled": false, "status": "UNKNOWN",
         "region": {"status": "MET", "limits": ["부산광역시"], "reasons": []},
         "license": {"status": "UNKNOWN",
           "groups": [{"groupNo": 1, "licenses": [{"code": "1468", "name": "소프트웨어사업자"}]}],
           "reasons": [{"code": "COMPANY_LICENSE_EMPTY", "groupNo": null, "required": null,
                        "missing": null, "limits": null, "companyRegion": null}]},
         "collectedAt": "2026-12-07T10:00:00+09:00"},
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
       "error": {"code": "BID_NOT_FOUND", "message": "공고를 찾을 수 없습니다."}}
      """;

  private static final String ACCEPTED_EXAMPLE =
      """
      {"success": true, "data": {"questionId": 12, "status": "PENDING"}, "error": null}
      """;

  private static final String IN_PROGRESS_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "AI_QUESTION_IN_PROGRESS", "message": "진행 중인 질문이 있습니다.",
                 "details": {"questionId": 5}}}
      """;

  private final BidQualificationService service;
  private final BidQualificationExplainService explainService;

  public BidQualificationController(
      BidQualificationService service, BidQualificationExplainService explainService) {
    this.service = service;
    this.explainService = explainService;
  }

  @Operation(
      summary = "공고 참가 자격 판정: 지역·면허 제한과 내 회사 프로필 비교",
      description =
          "로그인 필요(Authorize에 Access 토큰). 공고번호 앞뒤 공백 정리와 대문자 변환은 서버가 한다. 최신 차수를 판정하고, 취소 공고면 canceled가 true다. status는 MET(충족)·NOT_MET(미충족)·UNKNOWN(확인 필요)이고 나쁜 쪽을 따른다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "성공",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "판정", value = OK_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "공고번호가 빈 값 등 잘못됨",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "Access 없음·만료·탈퇴 회원",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "인증 실패", value = UNAUTHORIZED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "공고 없음",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없음", value = NOT_FOUND_EXAMPLE)))
      })
  @GetMapping("/{bidNo}/qualification")
  public ApiResponse<BidQualificationResponse> getQualification(
      @AuthenticationPrincipal AuthMember authMember, @PathVariable String bidNo) {
    return ApiResponse.ok(service.getQualification(authMember.memberId(), bidNo));
  }

  @Operation(
      summary = "공고 참가 자격 설명 만들기: 자격을 내 회사 정보와 비교한 AI 설명 접수",
      description =
          "로그인 필요(Authorize에 Access 토큰). 요청 본문은 없다. 확인 순서는 401, 400(번호 빈 값·20자 초과), 404(공고 없음), 진행 중인 AI 질문이 있으면 429, 아니면 접수해 202. 처리 결과는 나중에 작업자가 채운다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "202",
            description = "접수됨",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "접수", value = ACCEPTED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "공고번호가 빈 값이거나 20자 초과",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "Access 없음·만료·탈퇴 회원",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "인증 실패", value = UNAUTHORIZED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "공고 없음",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없음", value = NOT_FOUND_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "429",
            description = "진행 중인 AI 질문이 있음",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "진행 중", value = IN_PROGRESS_EXAMPLE)))
      })
  @PostMapping("/{bidNo}/qualification/explain")
  @ResponseStatus(HttpStatus.ACCEPTED)
  public ApiResponse<AiQuestionCreated> explain(
      @AuthenticationPrincipal AuthMember authMember, @PathVariable String bidNo) {
    return ApiResponse.ok(explainService.explain(authMember.memberId(), bidNo));
  }
}
