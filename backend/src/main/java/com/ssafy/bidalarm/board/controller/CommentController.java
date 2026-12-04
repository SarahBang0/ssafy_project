package com.ssafy.bidalarm.board.controller;

import com.ssafy.bidalarm.board.dto.CommentListResponse;
import com.ssafy.bidalarm.board.service.CommentListService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 댓글 API. FR-BOARD-04.1·04.2 댓글 목록 */
@RestController
public class CommentController {

  private static final String LIST_OK_EXAMPLE =
      """
      {"success": true,
       "data": {"page": 1, "size": 20, "totalCount": 1, "commentCount": 2, "items": [
         {"commentId": 11, "parentId": null, "content": "저도 궁금해요",
          "author": {"companyId": 3, "companyName": "우리정보", "withdrawn": false},
          "mine": false, "deleted": false,
          "createdAt": "2026-12-04T10:00:00+09:00", "updatedAt": "2026-12-04T10:00:00+09:00",
          "replies": [
            {"commentId": 12, "parentId": 11, "content": "공고문 3쪽에 있어요",
             "author": {"companyId": 4, "companyName": "가나다건설", "withdrawn": false},
             "mine": true, "deleted": false,
             "createdAt": "2026-12-04T10:05:00+09:00", "updatedAt": "2026-12-04T10:05:00+09:00"}]}]},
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

  private final CommentListService commentListService;

  public CommentController(CommentListService commentListService) {
    this.commentListService = commentListService;
  }

  @Operation(
      summary = "댓글 목록: 글 하나의 댓글과 답글",
      description =
          "로그인 없이 부른다 (선택 인증). items는 최상위 댓글이고 오래된 것부터(같은 초면 번호가 작은 것 먼저) page(기본 1)쪽, 20개씩 준다(size는 받지 않는다)."
              + " totalCount는 보이는 최상위 수(지운 자리 포함), commentCount는 지우지 않은 댓글·답글 수다. 지운 댓글에 남은 답글이 있으면 deleted true, 본문·글쓴이·시각 null인 자리로 나온다."
              + " 최상위에는 replies(답글, 없으면 [])가 늘 있고 답글에는 replies 키가 없다."
              + " 글쓴이는 회사명만 보이고 탈퇴한 회원은 author가 withdrawn true에 회사 정보 null이다."
              + " 로그인한 쓴 회원이 보면 mine이 true다. Access가 만료·잘못되면 401.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "댓글 목록",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "목록", value = LIST_OK_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "글 번호나 page가 숫자가 아니거나 범위를 넘음, page가 1보다 작음",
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
  @GetMapping("/api/posts/{postId}/comments")
  public ApiResponse<CommentListResponse> list(
      @PathVariable long postId,
      @RequestParam(required = false) Integer page,
      @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(commentListService.list(postId, page, member));
  }
}
