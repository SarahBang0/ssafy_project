package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.MemberInfo;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import org.springframework.stereotype.Service;

/** 내 정보 조회. FR-USER-05.1 */
@Service
public class MemberService {

  private final MemberMapper memberMapper;

  public MemberService(MemberMapper memberMapper) {
    this.memberMapper = memberMapper;
  }

  public MemberInfo getMyInfo(long memberId) {
    MemberInfo member = memberMapper.findActiveInfoById(memberId);
    if (member == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    return member;
  }

  public MemberInfo updateName(long memberId, String name) {
    throw new UnsupportedOperationException("FR-USER-05.2 미구현");
  }
}
