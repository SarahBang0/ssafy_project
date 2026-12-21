package com.ssafy.bidalarm.prespec.controller;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.prespec.dto.PreSpecSearchRequest;
import com.ssafy.bidalarm.prespec.dto.PreSpecSearchResponse;
import com.ssafy.bidalarm.prespec.service.PreSpecSearchService;
import com.ssafy.bidalarm.watch.service.WatchedPreSpecMarker;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 사전규격 검색 API. FR-BID-02.36 */
@RestController
@RequestMapping("/api/pre-specs")
public class PreSpecSearchController {

  private static final String OK_EXAMPLE =
      """
      {"success": true,
       "data": {
         "items": [{"preSpecNo": "R26BD00123456", "title": "국세청 AI 시스템 구축 사전규격",
                    "demandAgencyName": "국세청", "budgetAmount": 1553562760,
                    "opinionCloseAt": "2026-12-10T18:00:00+09:00",
                    "registeredAt": "2026-12-03T09:00:00+09:00",
                    "attachmentUrl": "https://www.g2b.go.kr/pre-spec/R26BD00123456.hwp",
                    "watched": false}],
         "page": 1, "size": 20, "totalCount": 1,
         "collectedAt": "2026-12-03T10:00:00+09:00"},
       "error": null}
      """;

  private static final String INVALID_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "INVALID_INPUT", "message": "요청 값이 올바르지 않습니다."}}
      """;

  private final PreSpecSearchService preSpecSearchService;
  private final WatchedPreSpecMarker watchedPreSpecMarker;

  public PreSpecSearchController(
      PreSpecSearchService preSpecSearchService, WatchedPreSpecMarker watchedPreSpecMarker) {
    this.preSpecSearchService = preSpecSearchService;
    this.watchedPreSpecMarker = watchedPreSpecMarker;
  }

  @Operation(
      summary = "사전규격 검색: 조건으로 사전규격 전체 목록 조회",
      description =
          "로그인 없이 부른다. 조건은 모두 선택이며 서로 AND. 기본은 의견 마감 전 사전규격만, 최신순, 1쪽 20건."
              + " keyword는 공고명 낱말을 모두 포함(AND), agency는 수요기관명 한 구절,"
              + " minPrice·maxPrice는 배정예산 범위(1원 이하·없음은 금액 조건이 있으면 빠짐),"
              + " closeFrom·closeTo는 의견 마감일(yyyy-MM-dd), includeClosed는 마감 지난 것 포함,"
              + " sort는 latest|closeAt|price, page는 1부터, size는 1~100."
              + " 분류·협상·기관코드는 받지 않는다. 본공고 번호가 붙은 사전규격은 나오지 않는다."
              + " 로그인하면(Authorization 헤더) 카드의 watched가 그 회사의 찜 여부다. 잘못된 값은 400.",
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
  public ApiResponse<PreSpecSearchResponse> search(
      @Valid PreSpecSearchRequest request, @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(
        watchedPreSpecMarker.mark(member, preSpecSearchService.search(request.toCondition())));
  }
}
