package com.ssafy.bidalarm.bid.controller;

import com.ssafy.bidalarm.bid.service.BidRelatedPostsService;
import com.ssafy.bidalarm.board.dto.PostListResponse;
import com.ssafy.bidalarm.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 공고별 관련 글 API. FR-BID-04.1 */
@RestController
@RequestMapping("/api/bids")
public class BidRelatedPostsController {

  private final BidRelatedPostsService service;

  public BidRelatedPostsController(BidRelatedPostsService service) {
    this.service = service;
  }

  @Operation(
      summary = "공고별 관련 글: 이 공고에 붙은 글 목록",
      description =
          "로그인 없이 부른다. page(기본 1)·size(기본 20, 1~100)만 받고 응답은 글 목록과 같다 (items에 postId·category·title·author·bid·createdAt·commentCount). 확인 순서는 공고번호·page·size 400, 공고 없음 404다.")
  @GetMapping("/{bidNo}/posts")
  public ApiResponse<PostListResponse> list(
      @PathVariable String bidNo,
      @RequestParam(required = false) Integer page,
      @RequestParam(required = false) Integer size) {
    return ApiResponse.ok(service.list(bidNo, page, size));
  }
}
