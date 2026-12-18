package com.ssafy.bidalarm.board.controller;

import com.ssafy.bidalarm.board.dto.PostListResponse;
import com.ssafy.bidalarm.board.service.MyPostsService;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.response.ApiResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 내가 쓴 글 목록 API. FR-MYPAGE-02.1 (빈 껍데기) */
@RestController
@RequestMapping("/api/members/me/posts")
public class MyPostsController {

  private final MyPostsService myPostsService;

  public MyPostsController(MyPostsService myPostsService) {
    this.myPostsService = myPostsService;
  }

  @GetMapping
  public ApiResponse<PostListResponse> list(
      @RequestParam(required = false) Integer page,
      @RequestParam(required = false) Integer size,
      @AuthenticationPrincipal AuthMember member) {
    return ApiResponse.ok(myPostsService.list(member, page, size));
  }
}
