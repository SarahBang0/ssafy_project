package com.ssafy.bidalarm.board.service;

import com.ssafy.bidalarm.board.dto.MyCommentListResponse;
import com.ssafy.bidalarm.global.auth.AuthMember;
import org.springframework.stereotype.Service;

/** 내가 쓴 댓글 목록. FR-MYPAGE-02.2 (빈 껍데기) */
@Service
public class MyCommentsService {

  public MyCommentListResponse list(AuthMember member, Integer page, Integer size) {
    throw new UnsupportedOperationException("FR-MYPAGE-02.2 미구현");
  }
}
