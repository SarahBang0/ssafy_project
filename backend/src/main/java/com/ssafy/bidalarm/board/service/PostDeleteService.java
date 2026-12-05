package com.ssafy.bidalarm.board.service;

import com.ssafy.bidalarm.board.dto.PostRow;
import com.ssafy.bidalarm.board.mapper.PostMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import org.springframework.stereotype.Service;

/** 글 지우기. FR-BOARD-01.4 */
@Service
public class PostDeleteService {

  private final MemberMapper memberMapper;
  private final PostMapper postMapper;

  public PostDeleteService(MemberMapper memberMapper, PostMapper postMapper) {
    this.memberMapper = memberMapper;
    this.postMapper = postMapper;
  }

  public void delete(long postId, AuthMember member) {
    long memberId = member.memberId();
    if (memberMapper.findActiveInfoById(memberId) == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    PostRow post = postMapper.findById(postId);
    if (post == null) {
      throw new BusinessException(ErrorCode.POST_NOT_FOUND);
    }
    if (post.memberId() == null || post.memberId().longValue() != memberId) {
      throw new BusinessException(ErrorCode.FORBIDDEN, "내가 쓴 글만 지울 수 있어요");
    }
    if (postMapper.delete(postId, memberId) == 0) {
      throw new BusinessException(ErrorCode.POST_NOT_FOUND);
    }
  }
}
