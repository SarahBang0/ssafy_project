package com.ssafy.bidalarm.board.service;

import com.ssafy.bidalarm.board.dto.PostListResponse;
import com.ssafy.bidalarm.global.auth.AuthMember;
import org.springframework.stereotype.Service;

/** 내가 쓴 글 목록. FR-MYPAGE-02.1 (빈 껍데기) */
@Service
public class MyPostsService {

  public PostListResponse list(AuthMember member, Integer page, Integer size) {
    throw new UnsupportedOperationException("FR-MYPAGE-02.1 미구현");
  }
}
