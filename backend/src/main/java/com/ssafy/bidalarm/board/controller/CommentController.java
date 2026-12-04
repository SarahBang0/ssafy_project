package com.ssafy.bidalarm.board.controller;

import com.ssafy.bidalarm.board.dto.CommentCreateRequest;
import com.ssafy.bidalarm.board.dto.CommentItem;
import com.ssafy.bidalarm.board.dto.CommentListResponse;
import com.ssafy.bidalarm.board.dto.CommentUpdateRequest;
import com.ssafy.bidalarm.board.service.CommentCreateService;
import com.ssafy.bidalarm.board.service.CommentDeleteService;
import com.ssafy.bidalarm.board.service.CommentListService;
import com.ssafy.bidalarm.board.service.CommentUpdateService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 댓글 API. FR-BOARD-04.1·04.2 댓글 목록, FR-BOARD-04.3·04.4 댓글 쓰기, FR-BOARD-04.5 댓글 고치기, FR-BOARD-04.6
 * 댓글 지우기
 */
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

  private static final String COMMENT_NOT_FOUND_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "COMMENT_NOT_FOUND", "message": "댓글을 찾을 수 없어요"}}
      """;

  private static final String CREATED_EXAMPLE =
      """
      {"success": true,
       "data": {"commentId": 13, "parentId": null, "content": "공고문 3쪽에 있어요",
        "author": {"companyId": 4, "companyName": "가나다건설", "withdrawn": false},
        "mine": true, "deleted": false,
        "createdAt": "2026-12-04T10:10:00+09:00", "updatedAt": "2026-12-04T10:10:00+09:00"},
       "error": null}
      """;

  private static final String FORBIDDEN_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "FORBIDDEN", "message": "내가 쓴 댓글만 고칠 수 있어요"}}
      """;

  private static final String DELETE_FORBIDDEN_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "FORBIDDEN", "message": "내가 쓴 댓글만 지울 수 있어요"}}
      """;

  private static final String DELETE_OK_EXAMPLE =
      """
      {"success": true, "data": null, "error": null}
      """;

  private final CommentListService commentListService;
  private final CommentCreateService commentCreateService;
  private final CommentUpdateService commentUpdateService;
  private final CommentDeleteService commentDeleteService;

  public CommentController(
      CommentListService commentListService,
      CommentCreateService commentCreateService,
      CommentUpdateService commentUpdateService,
      CommentDeleteService commentDeleteService) {
    this.commentListService = commentListService;
    this.commentCreateService = commentCreateService;
    this.commentUpdateService = commentUpdateService;
    this.commentDeleteService = commentDeleteService;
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

  @Operation(
      summary = "댓글 쓰기: 로그인한 회원이 글에 댓글을 쓴다",
      description =
          "content(비어 있지 않게, 500자까지, 받은 그대로 저장)와 parentId만 받고 모르는 키는 무시한다(parentId는 답글이면 부모 댓글 번호, 없거나 null이면 최상위)."
              + " 글쓴이는 Access 토큰의 회원이다. 확인 순서는 로그인 401, 번호가 숫자 아님·요청 본문 없음·깨진 JSON 400, 탈퇴한 회원 401, 없는 글 404, 부모 댓글(parentId가 있을 때) 없음·지워짐 404 COMMENT_NOT_FOUND·다른 글의 댓글·답글에 다는 답글 400, 본문 400이다. 답글은 한 단계뿐이다."
              + " 201과 함께 댓글 목록의 항목 하나와 같은 모양(replies 없음)을 준다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "201",
            description = "댓글 저장됨",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "댓글", value = CREATED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description =
                "글 번호나 parentId가 숫자가 아님, 요청 본문 없음·깨진 JSON, 다른 글의 댓글이나 답글에 다는 답글, 댓글이 비었거나 500자 초과",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "로그인하지 않았거나 Access가 만료·잘못됨, 탈퇴한 회원",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "인증 실패", value = UNAUTHORIZED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "글 없음, 부모 댓글 없음·지워짐(COMMENT_NOT_FOUND)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = {
                      @ExampleObject(name = "글 없음", value = NOT_FOUND_EXAMPLE),
                      @ExampleObject(name = "부모 댓글 없음", value = COMMENT_NOT_FOUND_EXAMPLE)
                    }))
      })
  @PostMapping("/api/posts/{postId}/comments")
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<CommentItem> create(
      @PathVariable long postId,
      @RequestBody CommentCreateRequest request,
      @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(commentCreateService.create(postId, member, request));
  }

  @Operation(
      summary = "댓글 고치기: 내가 쓴 댓글의 내용을 고친다",
      description =
          "content(비어 있지 않게, 500자까지, 받은 그대로 저장)만 받고 모르는 키(parentId 등)는 무시한다."
              + " 확인 순서는 로그인 401, 번호가 숫자 아님·요청 본문 없음·깨진 JSON 400, 탈퇴한 회원 401, 없는 댓글·지운 댓글 404 COMMENT_NOT_FOUND, 남의 댓글 403, 본문 400이다."
              + " 200과 함께 댓글 목록의 항목 하나와 같은 모양(replies 없음)을 준다. 동시에 지워지면 404다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "댓글 고쳐짐",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "댓글", value = CREATED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "번호가 숫자가 아님, 요청 본문 없음·깨진 JSON, 댓글이 비었거나 500자 초과",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "로그인하지 않았거나 Access가 만료·잘못됨, 탈퇴한 회원",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "인증 실패", value = UNAUTHORIZED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "403",
            description = "남의 댓글",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "권한 없음", value = FORBIDDEN_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "댓글 없음·지워짐(COMMENT_NOT_FOUND)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없음", value = COMMENT_NOT_FOUND_EXAMPLE)))
      })
  @PutMapping("/api/comments/{commentId}")
  public ApiResponse<CommentItem> update(
      @PathVariable long commentId,
      @RequestBody CommentUpdateRequest request,
      @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(commentUpdateService.update(commentId, member, request));
  }

  @Operation(
      summary = "댓글 지우기: 내가 쓴 댓글을 지운다",
      description =
          "행은 남기고 지운 시각을 적고 본문을 비운다(되돌릴 수 없다). 답글이 남아 있으면 목록에 지운 자리로 나오고 commentCount는 1 줄어든다."
              + " 확인 순서는 로그인 401, 번호가 숫자 아님 400, 탈퇴한 회원 401, 없는 댓글·지운 댓글 404 COMMENT_NOT_FOUND, 남의 댓글 403이다."
              + " 200과 data는 null이다. 동시에 두 번 지우면 하나는 200, 하나는 404다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "댓글 지워짐",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "지워짐", value = DELETE_OK_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "번호가 숫자가 아님",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "로그인하지 않았거나 Access가 만료·잘못됨, 탈퇴한 회원",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "인증 실패", value = UNAUTHORIZED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "403",
            description = "남의 댓글",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "권한 없음", value = DELETE_FORBIDDEN_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "댓글 없음·이미 지움(COMMENT_NOT_FOUND)",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없음", value = COMMENT_NOT_FOUND_EXAMPLE)))
      })
  @DeleteMapping("/api/comments/{commentId}")
  public ApiResponse<Void> delete(
      @PathVariable long commentId, @AuthenticationPrincipal AuthMember member) {
    commentDeleteService.delete(commentId, member);
    return ApiResponse.ok(null);
  }
}
