package com.ssafy.bidalarm.prespec.controller;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.prespec.dto.PreSpecChecklistCreateResult;
import com.ssafy.bidalarm.prespec.dto.PreSpecChecklistResponse;
import com.ssafy.bidalarm.prespec.service.PreSpecChecklistService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 사전규격 체크리스트 조회 API. FR-PRESPEC-02.3 */
@Tag(name = "사전규격", description = "사전규격 조회")
@RestController
@RequestMapping("/api/pre-specs")
public class PreSpecChecklistController {

  private static final String OK_EXAMPLE =
      """
      {"success": true,
       "data": {
         "preSpecNo": "R26BD00271675",
         "checklist": {
           "sections": [
             {"name": "제출 서류", "items": ["사업자등록증 [근거 1]"]},
             {"name": "투입 인력", "items": []},
             {"name": "수행 실적", "items": ["유사 실적 3건"]}],
           "citations": [{"n": 1, "title": "규격서.pdf", "location": "3쪽", "url": null}],
           "notice": null,
           "madeAt": "2026-12-07T10:00:00+09:00"}},
       "error": null}
      """;

  private static final String EMPTY_EXAMPLE =
      """
      {"success": true,
       "data": {"preSpecNo": "R26BD00271675", "checklist": null},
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

  private static final String ACCEPTED_EXAMPLE =
      """
      {"success": true, "data": {"questionId": 12, "status": "PENDING"}, "error": null}
      """;

  private static final String UNAUTHORIZED_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "UNAUTHORIZED", "message": "로그인이 필요합니다."}}
      """;

  private static final String IN_PROGRESS_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "AI_QUESTION_IN_PROGRESS", "message": "진행 중인 질문이 있습니다.",
                 "details": {"questionId": 5}}}
      """;

  private final PreSpecChecklistService service;

  public PreSpecChecklistController(PreSpecChecklistService service) {
    this.service = service;
  }

  @Operation(
      summary = "사전규격 체크리스트: 저장된 결과 조회",
      description =
          "로그인 없이 부른다. 번호는 앞뒤 공백을 지우고 대문자로 바꿔 찾는다. 정리한 뒤 빈 값이거나 20자를 넘으면 400, 사전규격이 없으면 404다. 저장된 체크리스트가 아직 없으면 200에 checklist가 null이다. madeAt은 만든 시각(+09:00)이다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "성공 (저장본이 없으면 checklist가 null)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = {
                      @ExampleObject(name = "저장본 있음", value = OK_EXAMPLE),
                      @ExampleObject(name = "저장본 없음", value = EMPTY_EXAMPLE)
                    })),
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
  @GetMapping("/{preSpecNo}/checklist")
  public ApiResponse<PreSpecChecklistResponse> get(@PathVariable String preSpecNo) {
    return ApiResponse.ok(service.get(preSpecNo));
  }

  @Operation(
      summary = "사전규격 체크리스트: 준비할 것 만들기",
      description =
          "로그인이 필요하다. 확인 순서는 401, 400(번호 빈 값·20자 초과), 404(사전규격 없음), 저장본이 있으면 200, 진행 중인 AI 질문이 있으면 429, 아니면 접수해 202다. 202의 questionId로 질문 상태를 조회한다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "이미 저장본이 있음 (GET과 같은 data)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "저장본 있음", value = OK_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "202",
            description = "접수됨",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "접수", value = ACCEPTED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "번호가 빈 값이거나 20자 초과",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "로그인 필요",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "인증 없음", value = UNAUTHORIZED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "사전규격 없음",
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
  @PostMapping("/{preSpecNo}/checklist")
  public ResponseEntity<ApiResponse<?>> create(
      @AuthenticationPrincipal AuthMember member, @PathVariable String preSpecNo) {
    PreSpecChecklistCreateResult result = service.create(member, preSpecNo);
    if (result.accepted() != null) {
      return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.ok(result.accepted()));
    }
    return ResponseEntity.ok(ApiResponse.ok(result.saved()));
  }
}
