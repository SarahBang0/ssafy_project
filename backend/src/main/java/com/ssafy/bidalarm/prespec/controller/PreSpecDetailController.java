package com.ssafy.bidalarm.prespec.controller;

import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.prespec.dto.PreSpecDetail;
import com.ssafy.bidalarm.prespec.service.PreSpecDetailService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 사전규격 상세 API. FR-PRESPEC-01.5 */
@Tag(name = "사전규격", description = "사전규격 조회")
@RestController
@RequestMapping("/api/pre-specs")
public class PreSpecDetailController {

  private static final String OK_EXAMPLE =
      """
      {"success": true,
       "data": {
         "preSpecNo": "9000000001", "title": "AI 민원 분석 시스템 구축",
         "orderAgencyName": "행정안전부", "demandAgencyName": "행정안전부",
         "budgetAmount": 1553562760,
         "opinionCloseAt": "2026-12-10T18:00:00+09:00",
         "registeredAt": "2026-12-01T09:00:00+09:00",
         "bidNoticeNos": ["R26BK01736987"],
         "attachments": [{"fileName": null, "url": "https://..."}],
         "deliveryDays": 120, "deliveryDeadline": null,
         "collectedAt": "2026-12-05T09:00:00+09:00",
         "watched": false, "memo": null},
       "error": null}
      """;

  private static final String NOT_FOUND_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "PRE_SPEC_NOT_FOUND", "message": "사전규격을 찾을 수 없습니다."}}
      """;

  private static final String INVALID_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "INVALID_INPUT", "message": "요청 값이 올바르지 않습니다."}}
      """;

  private final PreSpecDetailService preSpecDetailService;

  public PreSpecDetailController(PreSpecDetailService preSpecDetailService) {
    this.preSpecDetailService = preSpecDetailService;
  }

  @Operation(
      summary = "사전규격 상세: 사전규격 번호로 조회",
      description =
          "로그인 없이 부른다. 번호는 앞뒤 공백을 지우고 대문자로 바꿔 찾는다. 정리한 뒤 빈 값이거나 20자를 넘으면 400, 없으면 404다. 본공고가 연결됐거나 의견 마감이 지난 사전규격도 나온다. 날짜는 +09:00. 로그인하면(Authorization 헤더) watched·memo가 그 회사의 찜 여부와 메모다(01.6에서 채움, 지금은 false/null). collectedAt은 마지막 사전규격 수집 성공 시각이다.",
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
            description = "사전규격 없음",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없음", value = NOT_FOUND_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "번호가 빈 값이거나 20자 초과",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE)))
      })
  @GetMapping("/{preSpecNo}")
  public ApiResponse<PreSpecDetail> getDetail(@PathVariable String preSpecNo) {
    return ApiResponse.ok(preSpecDetailService.getDetail(preSpecNo));
  }
}
