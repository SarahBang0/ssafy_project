package com.ssafy.bidalarm.follow.service;

import com.ssafy.bidalarm.follow.dto.CompanyFollowersResponse;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.MemberInfo;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import org.springframework.stereotype.Service;

/** 내 회사 팔로워 목록. FR-FOLLOW-01.14 */
@Service
public class MyFollowersService {

  private final CompanyFollowersService companyFollowersService;
  private final MemberMapper memberMapper;

  public MyFollowersService(
      CompanyFollowersService companyFollowersService, MemberMapper memberMapper) {
    this.companyFollowersService = companyFollowersService;
    this.memberMapper = memberMapper;
  }

  /** 검사 순서: 로그인·활성 회원 401 → 입력 400. */
  public CompanyFollowersResponse list(Integer page, Integer size, String sort, AuthMember me) {
    MemberInfo info = me == null ? null : memberMapper.findActiveInfoById(me.memberId());
    if (info == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    return companyFollowersService.list(info.companyId(), page, size, sort, me);
  }
}
