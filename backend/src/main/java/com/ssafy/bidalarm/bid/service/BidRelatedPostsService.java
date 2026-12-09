package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.board.dto.PostListResponse;
import com.ssafy.bidalarm.board.service.PostListService;
import org.springframework.stereotype.Service;

/** 공고별 관련 글. 입력 400 먼저, 그다음 공고 404. FR-BID-04.1 */
@Service
public class BidRelatedPostsService {

  private final BidNoticeFinder finder;
  private final PostListService postListService;

  public BidRelatedPostsService(BidNoticeFinder finder, PostListService postListService) {
    this.finder = finder;
    this.postListService = postListService;
  }

  public PostListResponse list(String bidNo, Integer page, Integer size) {
    int[] pageAndSize = PostListService.checkPageAndSize(page, size);
    // find는 공고번호 형식 400을 먼저 내고, 그다음 없으면 404
    String savedBidNo = finder.find(bidNo).getBidNo();
    return postListService.listByBid(savedBidNo, pageAndSize[0], pageAndSize[1]);
  }
}
