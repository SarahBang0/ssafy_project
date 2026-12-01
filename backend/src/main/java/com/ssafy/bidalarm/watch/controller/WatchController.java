package com.ssafy.bidalarm.watch.controller;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import com.ssafy.bidalarm.watch.dto.WatchAddResponse;
import com.ssafy.bidalarm.watch.service.WatchAddResult;
import com.ssafy.bidalarm.watch.service.WatchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 공고 찜·해제 API. FR-WATCH-01.1 */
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

  private final WatchService watchService;

  public WatchController(WatchService watchService) {
    this.watchService = watchService;
  }

  @Operation(
      summary = "공고 찜: 우리 회사 찜 목록에 공고 담기",
      description =
          "처음이면 201, 이미 찜했으면 200으로 같은 watchId와 현재 단계(stage). 두 번 눌러도 오류가 없다."
              + " 공고번호 앞뒤 공백 정리와 대문자 변환은 서버가 한다. 마감 지난·취소·정정 차수 공고도 찜된다."
              + " 기본 체크리스트는 만들지 않는다.",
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
}
