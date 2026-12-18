package com.ssafy.bidalarm.board.service;

import com.ssafy.bidalarm.board.dto.PostListResponse;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import org.springframework.stereotype.Service;

/** 내가 쓴 글 목록. FR-MYPAGE-02.1 */
@Service
public class MyPostsService {

  private final MemberMapper memberMapper;
  private final PostListService postListService;

  public MyPostsService(MemberMapper memberMapper, PostListService postListService) {
    this.memberMapper = memberMapper;
    this.postListService = postListService;
  }

  public PostListResponse list(AuthMember member, Integer page, Integer size) {
    long memberId = member.memberId();
    if (memberMapper.findActiveInfoById(memberId) == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    int[] pageAndSize = PostListService.checkPageAndSize(page, size);
    return postListService.listByMember(memberId, pageAndSize[0], pageAndSize[1]);
  }
}
