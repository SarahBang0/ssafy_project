package com.ssafy.bidalarm.board.controller;

import com.ssafy.bidalarm.board.dto.MyCommentListResponse;
import com.ssafy.bidalarm.board.service.MyCommentsService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 내가 쓴 댓글 목록 API. FR-MYPAGE-02.2 */
@RestController
@RequestMapping("/api/members/me/comments")
public class MyCommentsController {

  private static final String OK_EXAMPLE =
      """
      {"success": true,
       "data": {
         "items": [{"commentId": 31, "postId": 12, "postTitle": "협상 계약 제안서 분량 질문",
                    "summaryLine": "저희는 50쪽 안쪽으로 냈습니다",
                    "createdAt": "2026-12-17T10:00:00+09:00",
                    "updatedAt": "2026-12-17T11:30:00+09:00"}],
         "page": 1, "size": 20, "totalCount": 1},
       "error": null}
      """;

  private final MyCommentsService myCommentsService;

  public MyCommentsController(MyCommentsService myCommentsService) {
    this.myCommentsService = myCommentsService;
  }

  @Operation(
      summary = "내가 쓴 댓글 목록: 로그인한 회원이 쓴 댓글·답글을 최신순으로",
      description =
          "지우지 않은 내 댓글과 답글만 최신순(같은 초면 번호가 큰 것 먼저)으로 page(기본 1)·size(기본 20, 1~100)쪽씩 준다."
              + " summaryLine은 본문을 한 줄로 줄여 앞 60자까지(넘으면 …), postTitle은 지금 글 제목이다."
              + " 확인 순서는 로그인 401, 탈퇴한 회원 401, page·size 범위 밖 400이다. 댓글이 없으면 200에 빈 items다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "내가 쓴 댓글 한 쪽",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "목록", value = OK_EXAMPLE)))
      })
  @GetMapping
  public ApiResponse<MyCommentListResponse> list(
      @RequestParam(required = false) Integer page,
      @RequestParam(required = false) Integer size,
      @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(myCommentsService.list(member, page, size));
  }
}
