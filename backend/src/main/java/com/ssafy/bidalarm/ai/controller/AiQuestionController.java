package com.ssafy.bidalarm.ai.controller;

import com.ssafy.bidalarm.ai.dto.AiQuestionCreated;
import com.ssafy.bidalarm.ai.dto.AiQuestionDetail;
import com.ssafy.bidalarm.ai.dto.AiQuestionRequest;
import com.ssafy.bidalarm.ai.service.AiQuestionService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** AI 질문 API. FR-AI-01.7 접수 */
@RestController
@RequestMapping("/api/ai/questions")
public class AiQuestionController {

  private static final String CREATED_EXAMPLE =
      """
      {"success": true, "data": {"questionId": 12, "status": "PENDING"}, "error": null}
      """;

  private static final String INVALID_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "INVALID_INPUT", "message": "질문은 1~500자로 써 주세요"}}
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

  private static final String IN_PROGRESS_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "AI_QUESTION_IN_PROGRESS",
                 "message": "답을 기다리는 질문이 있어요. 답이 나온 뒤 다시 물어봐 주세요",
                 "details": {"questionId": 12}}}
      """;

  private static final String DONE_EXAMPLE =
      """
      {"success": true, "data": {"questionId": 12, "targetType": "BID", "targetNo": "R26BK001",
       "question": "마감이 언제예요?", "status": "DONE",
       "answer": "입찰 마감은 12월 10일이에요",
       "citations": [{"n": 1, "title": "공고문", "location": "3쪽", "url": "https://example.test/doc.hwp"}],
       "notice": null, "docNotice": "문서에 없는 내용은 답하지 않았어요", "canceled": false,
       "errorCode": null, "errorMessage": null,
       "collectedAt": "2026-12-07T08:00:00+09:00", "createdAt": "2026-12-07T09:00:00+09:00",
       "answeredAt": "2026-12-07T09:00:20+09:00"}, "error": null}
      """;

  private static final String PENDING_EXAMPLE =
      """
      {"success": true, "data": {"questionId": 12, "targetType": "BID", "targetNo": "R26BK001",
       "question": "마감이 언제예요?", "status": "PENDING", "answer": null, "citations": null,
       "notice": null, "docNotice": null, "canceled": null, "errorCode": null,
       "errorMessage": null, "collectedAt": null, "createdAt": "2026-12-07T09:00:00+09:00",
       "answeredAt": null}, "error": null}
      """;

  private static final String FAILED_EXAMPLE =
      """
      {"success": true, "data": {"questionId": 12, "targetType": "BID", "targetNo": "R26BK001",
       "question": "마감이 언제예요?", "status": "FAILED", "answer": null, "citations": null,
       "notice": null, "docNotice": null, "canceled": null, "errorCode": "AI_TIMEOUT",
       "errorMessage": "답을 만드는 데 너무 오래 걸렸어요. 다시 물어봐 주세요",
       "collectedAt": null, "createdAt": "2026-12-07T09:00:00+09:00", "answeredAt": null},
       "error": null}
      """;

  private static final String QUESTION_NOT_FOUND_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "AI_QUESTION_NOT_FOUND", "message": "질문을 찾을 수 없어요"}}
      """;

  private final AiQuestionService aiQuestionService;

  public AiQuestionController(AiQuestionService aiQuestionService) {
    this.aiQuestionService = aiQuestionService;
  }

  @Operation(
      summary = "AI 질문 접수: 공고·사전규격에 질문 하나 접수",
      description =
          "질문을 PENDING으로 접수하고 바로 202를 준다. 답은 GET /api/ai/questions/{questionId}를 2초마다 불러 받는다."
              + " 회원당 PENDING·RUNNING 질문은 하나뿐이다. 확인 순서는 Access 없음·탈퇴 401, 입력 400,"
              + " 없는 대상 404, 기다리는 질문 429(error.details.questionId)이다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "202",
            description = "접수한 질문 번호와 상태",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "접수", value = CREATED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "질문이 1~500자가 아니거나 대상 종류·번호가 틀림",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "Access 없음·만료·탈퇴한 회원",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "로그인 필요", value = UNAUTHORIZED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "없는 공고 또는 사전규격",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없는 대상", value = NOT_FOUND_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "429",
            description = "답을 기다리는 질문이 이미 있음",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "대기 중", value = IN_PROGRESS_EXAMPLE)))
      })
  @PostMapping
  @ResponseStatus(HttpStatus.ACCEPTED)
  public ApiResponse<AiQuestionCreated> create(
      @RequestBody AiQuestionRequest request, @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(aiQuestionService.create(member, request));
  }

  @Operation(
      summary = "AI 질문 결과 조회: 질문 하나의 상태와 답",
      description =
          "내 질문 하나를 번호로 조회한다. DONE이면 답·근거·안내, FAILED면 errorCode·errorMessage를 주고,"
              + " 나머지 칸은 null이다. 만든 지 168시간이 지난 질문은 404이다."
              + " 확인 순서는 Access 없음·탈퇴 401, 없거나 남의 것이거나 168시간 지난 질문 404이다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "질문 상태와 답",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = {
                      @ExampleObject(name = "DONE", value = DONE_EXAMPLE),
                      @ExampleObject(name = "PENDING", value = PENDING_EXAMPLE),
                      @ExampleObject(name = "FAILED", value = FAILED_EXAMPLE)
                    })),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "질문 번호가 숫자가 아님",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "Access 없음·만료·탈퇴한 회원",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "로그인 필요", value = UNAUTHORIZED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "없거나 남의 것이거나 168시간이 지난 질문",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없는 질문", value = QUESTION_NOT_FOUND_EXAMPLE)))
      })
  @GetMapping("/{questionId}")
  public ApiResponse<AiQuestionDetail> get(
      @PathVariable long questionId, @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(aiQuestionService.get(member, questionId));
  }
}
