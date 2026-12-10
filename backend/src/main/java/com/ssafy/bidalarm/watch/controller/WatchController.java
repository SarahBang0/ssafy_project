package com.ssafy.bidalarm.watch.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.plan.dto.ChecklistBatchResponse;
import com.ssafy.bidalarm.watch.dto.WatchAddResponse;
import com.ssafy.bidalarm.watch.dto.WatchListRequest;
import com.ssafy.bidalarm.watch.dto.WatchListResponse;
import com.ssafy.bidalarm.watch.dto.WatchMemoRequest;
import com.ssafy.bidalarm.watch.dto.WatchMemoResponse;
import com.ssafy.bidalarm.watch.service.WatchAddResult;
import com.ssafy.bidalarm.watch.service.WatchChecklistService;
import com.ssafy.bidalarm.watch.service.WatchListService;
import com.ssafy.bidalarm.watch.service.WatchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 공고·사전규격 찜·해제, 메모, 내 찜 목록 API. FR-WATCH-01.1·01.2·02.1·03.1·03.3·03.4 */
@RestController
@RequestMapping("/api/watches")
public class WatchController {

  private static final String ADDED_EXAMPLE =
      """
      {"success": true, "data": {"watchId": 12, "stage": "NOTICE"}, "error": null}
      """;

  private static final String EXISTED_EXAMPLE =
      """
      {"success": true, "data": {"watchId": 12, "stage": "PREP"}, "error": null}
      """;

  private static final String PRE_SPEC_ADDED_EXAMPLE =
      """
      {"success": true, "data": {"watchId": 13, "stage": "PRE_SPEC"}, "error": null}
      """;

  private static final String PRE_SPEC_EXISTED_EXAMPLE =
      """
      {"success": true, "data": {"watchId": 13, "stage": "PRE_SPEC"}, "error": null}
      """;

  private static final String PRE_SPEC_NOT_FOUND_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "PRE_SPEC_NOT_FOUND", "message": "사전규격을 찾을 수 없습니다."}}
      """;

  private static final String REMOVED_EXAMPLE =
      """
      {"success": true, "data": null, "error": null}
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

  private static final String MEMO_SAVED_EXAMPLE =
      """
      {"success": true, "data": {"watchId": 12, "memo": "제안서 12/2까지"}, "error": null}
      """;

  private static final String MEMO_CLEARED_EXAMPLE =
      """
      {"success": true, "data": {"watchId": 12, "memo": null}, "error": null}
      """;

  private static final String WATCH_NOT_FOUND_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "WATCH_NOT_FOUND", "message": "찜을 찾을 수 없습니다."}}
      """;

  private static final String MEMO_TOO_LONG_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "INVALID_INPUT", "message": "메모는 2000자까지 쓸 수 있어요"}}
      """;

  private static final String MEMO_DESCRIPTION =
      "요청 {\"memo\": \"…\"}. 앞뒤 공백(전각 포함)을 지우고 저장하며, 안의 줄바꿈은 그대로 둔다."
          + " memo가 null이거나 지운 뒤 비면 메모를 삭제한다(응답 memo null). 2000자(코드포인트 기준)를 넘으면 400."
          + " memo 키가 없거나 문자열이 아니거나 본문이 없어도 400이다. 같은 회사 회원이면 누가 찜했든 바꿀 수 있고,"
          + " 메모만 바뀐다(단계·포기 상태는 그대로). 찜하지 않은 번호는 404 WATCH_NOT_FOUND.";

  private static final String BATCH_EXAMPLE =
      """
      {"success": true,
       "data": {"added": 1, "skipped": 1,
                "items": [{"itemId": 31, "title": "면허 확인", "done": false, "sortOrder": 5}]},
       "error": null}
      """;

  private static final String BATCH_DESCRIPTION =
      "요청 {\"titles\": [\"…\"]}. 제목마다 앞뒤 공백을 정리하고, 이미 있거나 요청 안에서 겹치는 제목은 건너뛰어(skipped)"
          + " 나머지만 순서대로 담는다(added, items). titles 키가 없거나 null이거나 배열이 아니거나 본문이 없어도 400이다."
          + " 확인 순서는 401, 400, 404이고 찜하지 않은 번호(또는 다른 회사 찜)는 404 WATCH_NOT_FOUND다.";

  private static final String LIST_EXAMPLE =
      """
      {"success": true,
       "data": {
         "items": [{
           "watchId": 12, "targetType": "BID",
           "bid": {"bidNoticeNo": "R26BK01736987", "bidNoticeOrd": "001", "title": "OO초 급식실 개선공사",
                   "demandAgencyName": "OO교육청", "estimatedPrice": 350000000, "budgetAmount": 385000000,
                   "closeAt": "2026-12-21T10:00:00+09:00", "noticeKind": "변경공고",
                   "isNegotiation": false, "watched": true},
           "preSpec": null, "memo": "제안서 12/2까지", "stage": "PREP", "gaveUpAt": null,
           "closeAt": "2026-12-21T10:00:00+09:00", "closed": false, "canceled": false
         }, {
           "watchId": 15, "targetType": "PRE_SPEC", "bid": null,
           "preSpec": {"preSpecNo": "R26BD00000201", "title": "OO시스템 구축 사전규격",
                       "demandAgencyName": "OO시", "budgetAmount": 150000000,
                       "opinionCloseAt": "2026-12-24T18:00:00+09:00",
                       "registeredAt": "2026-12-17T09:00:00+09:00",
                       "attachmentUrl": "https://example.go.kr/spec/R26BD00000201.pdf", "watched": true},
           "memo": null, "stage": "PRE_SPEC", "gaveUpAt": null,
           "closeAt": "2026-12-24T18:00:00+09:00", "closed": false, "canceled": false
         }],
         "page": 1, "size": 20, "totalCount": 2,
         "counts": {"all": 2, "active": 2, "closed": 0, "stopped": 0},
         "collectedAt": "2026-12-01T10:00:00+09:00"
       },
       "error": null}
      """;

  private static final String UNAUTHORIZED_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "UNAUTHORIZED", "message": "로그인이 필요해요"}}
      """;

  private final WatchService watchService;
  private final WatchListService watchListService;
  private final WatchChecklistService watchChecklistService;

  public WatchController(
      WatchService watchService,
      WatchListService watchListService,
      WatchChecklistService watchChecklistService) {
    this.watchService = watchService;
    this.watchListService = watchListService;
    this.watchChecklistService = watchChecklistService;
  }

  @Operation(
      summary = "내 찜 목록: 우리 회사가 찜한 공고·사전규격",
      description =
          "회사 단위로 같은 회사 회원 모두의 찜이 나온다. 공고 찜(targetType BID)은 bid에 최신 차수 카드가, 사전규격 찜(PRE_SPEC)은 preSpec에 카드가 담기고"
              + " 다른 쪽은 null이다. 카드의 watched는 늘 true다."
              + " 마감 지난·취소·포기한 찜도 숨기지 않고, closed(마감 지남)·canceled(취소됨)는 공고 최신 차수 기준으로 계산한다."
              + " 사전규격 찜은 closeAt이 의견 등록 마감이고 마감이 없으면 closed는 false, canceled는 늘 false다."
              + " sort=closeAt(생략·빈 값도 같음)은 공고·사전규격을 섞어 마감 전 찜을 마감 빠른 순, 마감 지난 찜을 최근 마감 먼저,"
              + " 마감 없는 찜을 맨 뒤에 두고 같은 마감이면 나중에 찜한 것이 먼저다."
              + " page(기본 1)·size(기본 20, 1~100)로 쪽을 나누며 마지막 쪽을 넘으면 items가 빈 배열이다."
              + " status(ACTIVE 진행 중·CLOSED 마감 지남·STOPPED 포기·취소)와 type(BID·PRE_SPEC)으로 거를 수 있고, 생략·빈 값은 전체다."
              + " counts(all·active·closed·stopped)는 탭 건수로 type만 반영하고 status는 반영하지 않는다."
              + " 값이 범위 밖이거나 숫자가 아니거나 sort가 closeAt이 아니면 400이다."
              + " 공고 데이터가 없는 공고 찜은 목록과 totalCount에서 빠진다. collectedAt은 마지막 성공 수집 끝 시각(없으면 null)이다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "내 찜 목록 (없으면 items 빈 배열)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "목록", value = LIST_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description =
                "page·size 범위 밖이거나 숫자 아님, sort가 closeAt이 아님, status·type이 정한 값이 아님(소문자·공백·두 번 포함)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "로그인 안 됨",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "인증 실패", value = UNAUTHORIZED_EXAMPLE)))
      })
  @GetMapping
  public ApiResponse<WatchListResponse> list(
      @AuthenticationPrincipal AuthMember authMember, @Valid WatchListRequest request) {
    return ApiResponse.ok(
        watchListService.list(
            authMember,
            request.pageOrDefault(),
            request.sizeOrDefault(),
            request.statusOrNull(),
            request.typeOrNull()));
  }

  @Operation(
      summary = "공고 찜: 우리 회사 찜 목록에 공고 담기",
      description =
          "처음이면 201, 이미 찜했으면 200으로 같은 watchId와 현재 단계(stage). 두 번 눌러도 오류가 없다."
              + " 공고번호 앞뒤 공백 정리와 대문자 변환은 서버가 한다. 마감 지난·취소·정정 차수 공고도 찜된다."
              + " 처음 찜할 때(201)만 기본 체크리스트 항목 4개(서류 확인·제안서·가격 결정·투찰)를 함께 만든다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "201",
            description = "처음 찜함",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "새로 찜", value = ADDED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "이미 찜한 공고 (같은 watchId, 현재 단계)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "이미 찜", value = EXISTED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "공고 없음",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없음", value = NOT_FOUND_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "공고번호가 비었거나 20자 초과",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE)))
      })
  @PostMapping("/{bidNo}")
  public ResponseEntity<ApiResponse<WatchAddResponse>> add(
      @AuthenticationPrincipal AuthMember authMember, @PathVariable String bidNo) {
    WatchAddResult result = watchService.addBidWatch(authMember, bidNo);
    return ResponseEntity.status(result.created() ? 201 : 200)
        .body(ApiResponse.ok(result.response()));
  }

  @Operation(
      summary = "공고 찜 해제: 우리 회사 찜에서 공고 빼기",
      description =
          "찜하지 않았거나 없는 공고번호여도, 두 번 눌러도 200이다. 체크리스트도 함께 지워진다." + " 다른 회사의 찜과 사전규격 찜은 건드리지 않는다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "해제됨 (이미 해제된 경우도 같다)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "해제", value = REMOVED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "공고번호가 비었거나 20자 초과",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE)))
      })
  @DeleteMapping("/{bidNo}")
  public ApiResponse<Void> remove(
      @AuthenticationPrincipal AuthMember authMember, @PathVariable String bidNo) {
    watchService.removeBidWatch(authMember, bidNo);
    return ApiResponse.ok(null);
  }

  @Operation(
      summary = "사전규격 찜: 우리 회사 찜 목록에 사전규격 담기",
      description =
          "처음이면 201, 이미 찜했으면 200으로 같은 watchId와 현재 단계(stage). 두 번 눌러도 오류가 없다."
              + " 사전규격번호 앞뒤 공백 정리와 대문자 변환은 서버가 한다. 처음 찜하면 단계는 PRE_SPEC이고,"
              + " 본공고가 연결됐거나 의견 등록 기간이 지난 사전규격도 찜된다."
              + " 처음 찜할 때(201)만 기본 체크리스트 항목 4개(서류 확인·제안서·가격 결정·투찰)를 함께 만든다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "201",
            description = "처음 찜함",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "새로 찜", value = PRE_SPEC_ADDED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "이미 찜한 사전규격 (같은 watchId, 현재 단계)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "이미 찜", value = PRE_SPEC_EXISTED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "사전규격 없음",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없음", value = PRE_SPEC_NOT_FOUND_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "사전규격번호가 비었거나 20자 초과",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE)))
      })
  @PostMapping("/pre-specs/{preSpecNo}")
  public ResponseEntity<ApiResponse<WatchAddResponse>> addPreSpec(
      @AuthenticationPrincipal AuthMember authMember, @PathVariable String preSpecNo) {
    WatchAddResult result = watchService.addPreSpecWatch(authMember, preSpecNo);
    return ResponseEntity.status(result.created() ? 201 : 200)
        .body(ApiResponse.ok(result.response()));
  }

  @Operation(
      summary = "사전규격 찜 해제: 우리 회사 찜에서 사전규격 빼기",
      description =
          "찜하지 않았거나 없는 사전규격번호여도, 두 번 눌러도 200이다. 체크리스트도 함께 지워진다." + " 다른 회사의 찜과 공고 찜은 건드리지 않는다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "해제됨 (이미 해제된 경우도 같다)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "해제", value = REMOVED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "사전규격번호가 비었거나 20자 초과",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE)))
      })
  @DeleteMapping("/pre-specs/{preSpecNo}")
  public ApiResponse<Void> removePreSpec(
      @AuthenticationPrincipal AuthMember authMember, @PathVariable String preSpecNo) {
    watchService.removePreSpecWatch(authMember, preSpecNo);
    return ApiResponse.ok(null);
  }

  @Operation(
      summary = "공고 찜 메모 변경·삭제",
      description = MEMO_DESCRIPTION,
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "저장됨 (삭제하면 memo가 null)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = {
                      @ExampleObject(name = "저장", value = MEMO_SAVED_EXAMPLE),
                      @ExampleObject(name = "삭제", value = MEMO_CLEARED_EXAMPLE)
                    })),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "메모 2000자 초과, memo 키 없음·문자열 아님, 본문 없음, 번호가 비었거나 20자 초과",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "2000자 초과", value = MEMO_TOO_LONG_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "찜하지 않은 공고",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "찜 없음", value = WATCH_NOT_FOUND_EXAMPLE)))
      })
  @PatchMapping("/{bidNo}/memo")
  public ApiResponse<WatchMemoResponse> updateBidMemo(
      @AuthenticationPrincipal AuthMember authMember,
      @PathVariable String bidNo,
      @RequestBody WatchMemoRequest request) {
    return ApiResponse.ok(watchService.updateBidMemo(authMember, bidNo, request));
  }

  @Operation(
      summary = "사전규격 찜 메모 변경·삭제",
      description = MEMO_DESCRIPTION,
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "저장됨 (삭제하면 memo가 null)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = {
                      @ExampleObject(name = "저장", value = MEMO_SAVED_EXAMPLE),
                      @ExampleObject(name = "삭제", value = MEMO_CLEARED_EXAMPLE)
                    })),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "메모 2000자 초과, memo 키 없음·문자열 아님, 본문 없음, 번호가 비었거나 20자 초과",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "2000자 초과", value = MEMO_TOO_LONG_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "찜하지 않은 사전규격",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "찜 없음", value = WATCH_NOT_FOUND_EXAMPLE)))
      })
  @PatchMapping("/pre-specs/{preSpecNo}/memo")
  public ApiResponse<WatchMemoResponse> updatePreSpecMemo(
      @AuthenticationPrincipal AuthMember authMember,
      @PathVariable String preSpecNo,
      @RequestBody WatchMemoRequest request) {
    return ApiResponse.ok(watchService.updatePreSpecMemo(authMember, preSpecNo, request));
  }

  @Operation(
      summary = "공고 찜 체크리스트에 항목 여러 개 담기",
      description = BATCH_DESCRIPTION,
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "담음 (모두 건너뛰면 added 0, items 빈 배열)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "담기", value = BATCH_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "titles 칸이 올바르지 않음, 본문 없음, 번호가 비었거나 20자 초과",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "로그인 안 됨·탈퇴 회원",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "인증 실패", value = UNAUTHORIZED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "찜하지 않은 공고",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "찜 없음", value = WATCH_NOT_FOUND_EXAMPLE)))
      })
  @PostMapping("/{bidNo}/checklist")
  public ApiResponse<ChecklistBatchResponse> addBidChecklist(
      @AuthenticationPrincipal AuthMember authMember,
      @PathVariable String bidNo,
      @RequestBody JsonNode body) {
    return ApiResponse.ok(watchChecklistService.addToBid(authMember, bidNo, titlesOf(body)));
  }

  @Operation(
      summary = "사전규격 찜 체크리스트에 항목 여러 개 담기",
      description = BATCH_DESCRIPTION,
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "담음 (모두 건너뛰면 added 0, items 빈 배열)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "담기", value = BATCH_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "titles 칸이 올바르지 않음, 본문 없음, 번호가 비었거나 20자 초과",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "로그인 안 됨·탈퇴 회원",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "인증 실패", value = UNAUTHORIZED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "찜하지 않은 사전규격",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "찜 없음", value = WATCH_NOT_FOUND_EXAMPLE)))
      })
  @PostMapping("/pre-specs/{preSpecNo}/checklist")
  public ApiResponse<ChecklistBatchResponse> addPreSpecChecklist(
      @AuthenticationPrincipal AuthMember authMember,
      @PathVariable String preSpecNo,
      @RequestBody JsonNode body) {
    return ApiResponse.ok(
        watchChecklistService.addToPreSpec(authMember, preSpecNo, titlesOf(body)));
  }

  /** titles 칸만 꺼내 넘긴다. 객체가 아니거나 키가 없으면 null이고 검사는 ChecklistTitleBatch가 한다. */
  private static JsonNode titlesOf(JsonNode body) {
    return body != null && body.isObject() ? body.get("titles") : null;
  }
}
