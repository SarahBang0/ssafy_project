package com.ssafy.bidalarm.follow.service;

import com.ssafy.bidalarm.follow.dto.MyFollowingAgenciesResponse;
import com.ssafy.bidalarm.follow.mapper.AgencyFollowMapper;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import org.springframework.stereotype.Service;

/** 내가 팔로우한 기관 목록. FR-FOLLOW-03.5 */
@Service
public class MyFollowingAgenciesService {

  private final AgencyFollowMapper agencyFollowMapper;
  private final MemberMapper memberMapper;

  public MyFollowingAgenciesService(
      AgencyFollowMapper agencyFollowMapper, MemberMapper memberMapper) {
    this.agencyFollowMapper = agencyFollowMapper;
    this.memberMapper = memberMapper;
  }

  /** 검사 순서: 로그인·활성 회원 401 → 입력 400. */
  public MyFollowingAgenciesResponse list(Integer page, Integer size, AuthMember me) {
    if (me == null || memberMapper.findActiveInfoById(me.memberId()) == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    PageParams params = PageParams.of(page, size);
    return new MyFollowingAgenciesResponse(
        agencyFollowMapper.findMyFollowing(me.memberId(), params.size(), params.offset()),
        params.page(),
        params.size(),
        agencyFollowMapper.countMyFollowing(me.memberId()));
  }
}
