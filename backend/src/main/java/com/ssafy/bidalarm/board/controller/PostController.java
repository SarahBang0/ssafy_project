package com.ssafy.bidalarm.board.controller;

import com.ssafy.bidalarm.board.dto.PostDetail;
import com.ssafy.bidalarm.board.service.PostDetailService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 게시판 글 API. FR-BOARD-01.1 글 보기 */
@RestController
@RequestMapping("/api/posts")
public class PostController {

  private static final String OK_EXAMPLE =
      """
      {"success": true,
       "data": {
         "postId": 7, "category": "QUESTION", "title": "지역 제한 공고 질문",
         "content": "본문\\n둘째 줄",
         "author": {"companyId": 3, "companyName": "우리정보", "withdrawn": false},
         "mine": false,
         "createdAt": "2026-12-03T10:00:00+09:00", "updatedAt": "2026-12-03T10:00:00+09:00"},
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
       "error": {"code": "POST_NOT_FOUND", "message": "글을 찾을 수 없어요"}}
      """;

  private final PostDetailService postDetailService;

  public PostController(PostDetailService postDetailService) {
    this.postDetailService = postDetailService;
  }

  @Operation(
      summary = "글 보기: 글 번호로 글 하나 조회",
      description =
          "로그인 없이 부른다 (선택 인증). 글쓴이는 회사명만 보이고, 탈퇴한 회원의 글은 author가 withdrawn true에 회사 정보 null이다. 로그인한 쓴 회원이 보면 mine이 true다. Access가 만료·잘못되면 401.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "성공",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "글", value = OK_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "글 번호가 숫자가 아니거나 범위를 넘음",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "Access 토큰이 만료되었거나 잘못됨",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "인증 실패", value = UNAUTHORIZED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "글 없음",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없음", value = NOT_FOUND_EXAMPLE)))
      })
  @GetMapping("/{postId}")
  public ApiResponse<PostDetail> getPost(
      @PathVariable long postId, @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(postDetailService.getDetail(postId, member));
  }
}
