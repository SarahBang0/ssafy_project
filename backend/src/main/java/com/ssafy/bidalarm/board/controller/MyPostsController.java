package com.ssafy.bidalarm.board.controller;

import com.ssafy.bidalarm.board.dto.PostListResponse;
import com.ssafy.bidalarm.board.service.MyPostsService;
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

/** 내가 쓴 글 목록 API. FR-MYPAGE-02.1 */
@RestController
@RequestMapping("/api/members/me/posts")
public class MyPostsController {

  private static final String OK_EXAMPLE =
      """
      {"success": true,
       "data": {
         "items": [{"postId": 7, "category": "QUESTION", "title": "지역 제한 공고 질문",
                    "author": {"companyId": 3, "companyName": "우리정보", "withdrawn": false},
                    "bid": {"bidNoticeNo": "R26BK01736987", "title": "공고 제목", "status": "ACTIVE"},
                    "createdAt": "2026-12-03T10:00:00+09:00", "commentCount": 0}],
         "page": 1, "size": 20, "totalCount": 1},
       "error": null}
      """;

  private final MyPostsService myPostsService;

  public MyPostsController(MyPostsService myPostsService) {
    this.myPostsService = myPostsService;
  }

  @Operation(
      summary = "내가 쓴 글 목록: 로그인한 회원이 쓴 글을 최신순으로",
      description =
          "내가 쓴 글만 최신순(같은 초면 번호가 큰 글 먼저)으로 page(기본 1)·size(기본 20, 1~100)쪽씩 준다."
              + " 한 줄 모양은 글 목록과 같다. 확인 순서는 로그인 401, 탈퇴한 회원 401, page·size 범위 밖 400이다."
              + " 쓴 글이 없으면 200에 빈 items다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "내가 쓴 글 한 쪽",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "목록", value = OK_EXAMPLE)))
      })
  @GetMapping
  public ApiResponse<PostListResponse> list(
      @RequestParam(required = false) Integer page,
      @RequestParam(required = false) Integer size,
      @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(myPostsService.list(member, page, size));
  }
}
