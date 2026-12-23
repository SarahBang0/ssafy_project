package com.ssafy.bidalarm.board.controller;

import com.ssafy.bidalarm.board.dto.PostCreateRequest;
import com.ssafy.bidalarm.board.dto.PostDetail;
import com.ssafy.bidalarm.board.dto.PostListRequest;
import com.ssafy.bidalarm.board.dto.PostListResponse;
import com.ssafy.bidalarm.board.service.PostCreateService;
import com.ssafy.bidalarm.board.service.PostDeleteService;
import com.ssafy.bidalarm.board.service.PostDetailService;
import com.ssafy.bidalarm.board.service.PostListService;
import com.ssafy.bidalarm.board.service.PostUpdateService;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 게시판 글 API. FR-BOARD-01.1 글 보기, FR-BOARD-01.2 글 쓰기, FR-BOARD-01.3 글 고치기, FR-BOARD-01.4 글 지우기,
 * FR-BOARD-02.1 글 목록
 */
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

  private static final String CREATE_INVALID_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "INVALID_INPUT", "message": "제목은 1~100자로 입력해 주세요"}}
      """;

  private static final String LIST_OK_EXAMPLE =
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

  private static final String FORBIDDEN_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "FORBIDDEN", "message": "내가 쓴 글만 고칠 수 있어요"}}
      """;

  private static final String DELETE_FORBIDDEN_EXAMPLE =
      """
      {"success": false, "data": null,
       "error": {"code": "FORBIDDEN", "message": "내가 쓴 글만 지울 수 있어요"}}
      """;

  private final PostDetailService postDetailService;
  private final PostListService postListService;
  private final PostCreateService postCreateService;
  private final PostUpdateService postUpdateService;
  private final PostDeleteService postDeleteService;

  public PostController(
      PostDetailService postDetailService,
      PostListService postListService,
      PostCreateService postCreateService,
      PostUpdateService postUpdateService,
      PostDeleteService postDeleteService) {
    this.postDetailService = postDetailService;
    this.postListService = postListService;
    this.postCreateService = postCreateService;
    this.postUpdateService = postUpdateService;
    this.postDeleteService = postDeleteService;
  }

  @Operation(
      summary = "글 목록: 최신순(또는 오래된순) 한 쪽",
      description =
          "로그인 없이 부른다 (선택 인증). 최신순(같은 초면 번호가 큰 글 먼저)으로 page(기본 1)·size(기본 20, 1~100)쪽씩 준다."
              + " sort가 oldest면 오래된순(같은 초면 번호가 작은 글 먼저)이고, 생략하거나 그 밖의 값이면 최신순이다(400을 내지 않는다)."
              + " category는 QUESTION·INFO·BID_REVIEW·FREE만 쓸 수 있고 생략하거나 빈 값이면 전체다 (대소문자·공백을 고치지 않는다)."
              + " keyword는 앞뒤 공백을 뺀 뒤 100자까지(이모지는 2자)이고, 공백으로 나눈 낱말이 모두 제목이나 본문에 있는 글만 준다"
              + " (대소문자 무시, %·_·!·\\는 글자 그대로, 빈 값·공백뿐이면 전체, 101자 이상은 400)."
              + " 한 줄에는 본문이 없고 글쓴이는 회사명만 보인다."
              + " commentCount는 지우지 않은 댓글과 답글 수다(없으면 0). Access가 만료·잘못되면 401.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "글 목록 한 쪽",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "목록", value = LIST_OK_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "page·size 범위 밖이거나 숫자가 아님, category가 정해진 값이 아님",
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
                    examples = @ExampleObject(name = "인증 실패", value = UNAUTHORIZED_EXAMPLE)))
      })
  @GetMapping
  public ApiResponse<PostListResponse> list(PostListRequest request) {
    return ApiResponse.ok(postListService.list(request));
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

  @Operation(
      summary = "글 쓰기: 로그인한 회원이 새 글을 쓴다",
      description =
          "category(QUESTION·INFO·BID_REVIEW·FREE)·title(앞뒤 공백을 뺀 1~100자, 한 줄)·content(비어 있지 않게, 2,000자까지, 받은 그대로 저장)만 받고 모르는 키는 무시한다."
              + " 글쓴이는 Access 토큰의 회원이다. 확인 순서는 로그인 401, 요청 본문 없음·깨진 JSON 400, 탈퇴한 회원 401, 카테고리·제목·본문 순으로 첫 문구 하나 400이다. 201과 함께 글 보기와 같은 모양을 준다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "201",
            description = "글 저장됨",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "글", value = OK_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "본문 없음·깨진 JSON, 카테고리·제목·본문 규칙 위반",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = CREATE_INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "로그인하지 않았거나 Access 토큰이 만료·잘못됨, 탈퇴한 회원",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "인증 실패", value = UNAUTHORIZED_EXAMPLE)))
      })
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<PostDetail> create(
      @RequestBody PostCreateRequest request, @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(postCreateService.create(member, request));
  }

  @Operation(
      summary = "글 고치기: 내가 쓴 글의 카테고리·제목·본문을 바꾼다",
      description =
          "입력 규칙은 글 쓰기와 같다. 글쓴이·만든 시각은 바뀌지 않고 수정 시각만 바뀐다. 확인 순서는 로그인 401, 번호가 숫자 아님·요청 본문 없음·깨진 JSON 400, 탈퇴한 회원 401, 없는 글 404, 남의 글 403, 입력 규칙 위반 400이다. 200과 함께 글 보기와 같은 모양을 준다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "글 고쳐짐",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "글", value = OK_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "번호가 숫자 아님, 본문 없음·깨진 JSON, 카테고리·제목·본문 규칙 위반",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = CREATE_INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "로그인하지 않았거나 Access 토큰이 만료·잘못됨, 탈퇴한 회원",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "인증 실패", value = UNAUTHORIZED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "403",
            description = "남이 쓴 글",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "권한 없음", value = FORBIDDEN_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "글 없음",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없음", value = NOT_FOUND_EXAMPLE)))
      })
  @PutMapping("/{postId}")
  public ApiResponse<PostDetail> update(
      @PathVariable long postId,
      @RequestBody PostCreateRequest request,
      @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(postUpdateService.update(postId, member, request));
  }

  @Operation(
      summary = "글 지우기: 내가 쓴 글을 지운다",
      description =
          "지운 글은 되돌릴 수 없다. 확인 순서는 로그인 401, 번호가 숫자 아님 400, 탈퇴한 회원 401, 없는 글·이미 지운 글 404, 남의 글 403이다. 200과 함께 data는 null이다. 동시에 두 번 지우면 하나는 404다.",
      responses = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "글 지워짐",
            content =
                @Content(
                    mediaType = "application/json",
                    examples =
                        @ExampleObject(
                            name = "지움",
                            value = "{\"success\": true, \"data\": null, \"error\": null}"))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "번호가 숫자가 아니거나 범위를 넘음",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "잘못된 입력", value = INVALID_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "로그인하지 않았거나 Access 토큰이 만료·잘못됨, 탈퇴한 회원",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "인증 실패", value = UNAUTHORIZED_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "403",
            description = "남이 쓴 글",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "권한 없음", value = DELETE_FORBIDDEN_EXAMPLE))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "글 없음·이미 지움",
            content =
                @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(name = "없음", value = NOT_FOUND_EXAMPLE)))
      })
  @DeleteMapping("/{postId}")
  public ApiResponse<Void> delete(
      @PathVariable long postId, @AuthenticationPrincipal AuthMember member) {
    postDeleteService.delete(postId, member);
    return ApiResponse.ok(null);
  }
}
