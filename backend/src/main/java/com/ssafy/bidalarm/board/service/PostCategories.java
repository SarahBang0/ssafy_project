package com.ssafy.bidalarm.board.service;

import java.util.Set;

/** 글 카테고리 네 값. 목록 필터와 글 쓰기 검사가 같이 쓴다. */
final class PostCategories {

  static final Set<String> ALL = Set.of("QUESTION", "INFO", "BID_REVIEW", "FREE");

  private PostCategories() {}
}
