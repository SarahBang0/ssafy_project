package com.ssafy.bidalarm.board.controller;

import com.ssafy.bidalarm.board.dto.MyCommentListResponse;
import com.ssafy.bidalarm.board.service.MyCommentsService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 내가 쓴 댓글 목록 API. FR-MYPAGE-02.2 (빈 껍데기) */
@RestController
@RequestMapping("/api/members/me/comments")
public class MyCommentsController {

  private final MyCommentsService myCommentsService;

  public MyCommentsController(MyCommentsService myCommentsService) {
    this.myCommentsService = myCommentsService;
  }

  @GetMapping
  public ApiResponse<MyCommentListResponse> list(
      @RequestParam(required = false) Integer page,
      @RequestParam(required = false) Integer size,
      @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(myCommentsService.list(member, page, size));
  }
}
