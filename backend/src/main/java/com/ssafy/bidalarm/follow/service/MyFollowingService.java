package com.ssafy.bidalarm.follow.service;

import com.ssafy.bidalarm.follow.dto.MyFollowingResponse;
import com.ssafy.bidalarm.follow.mapper.FollowMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import org.springframework.stereotype.Service;

/** 내 팔로잉 목록. FR-FOLLOW-01.13 */
@Service
public class MyFollowingService {

  private final FollowMapper followMapper;
  private final MemberMapper memberMapper;

  public MyFollowingService(FollowMapper followMapper, MemberMapper memberMapper) {
    this.followMapper = followMapper;
    this.memberMapper = memberMapper;
  }

  /** 검사 순서: 로그인·활성 회원 401 → 입력 400. */
  public MyFollowingResponse list(Integer page, Integer size, String sort, AuthMember me) {
    if (me == null || memberMapper.findActiveInfoById(me.memberId()) == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    PageParams params = PageParams.of(page, size);
    FollowSort followSort = FollowSort.of(sort);
    return new MyFollowingResponse(
        followMapper.findMyFollowing(
            me.memberId(), followSort.name(), params.size(), params.offset()),
        params.page(),
        params.size(),
        followMapper.countMyFollowing(me.memberId()));
  }
}
