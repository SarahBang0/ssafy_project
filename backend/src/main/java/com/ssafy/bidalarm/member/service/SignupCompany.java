package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.GeneratedId;
import com.ssafy.bidalarm.member.dto.SignupKind;
import com.ssafy.bidalarm.member.dto.SignupRoute;
import com.ssafy.bidalarm.member.mapper.MemberMapper;

/** 가입 갈래에 따라 회사를 정한다 (초대 코드면 기존 회사 MEMBER, 아니면 새 회사 OWNER). FR-USER-07.6 */
final class SignupCompany {

  record Result(long companyId, String companyName, String role, String memberType) {}

  private SignupCompany() {}

  static Result resolve(MemberMapper memberMapper, SignupRoute route) {
    String memberType = route.kind() == SignupKind.PERSONAL ? "PERSONAL" : "COMPANY";
    if (route.kind() == SignupKind.COMPANY_JOIN) {
      Long found = memberMapper.findCompanyIdByInviteCode(route.inviteCode());
      if (found == null) {
        throw new BusinessException(ErrorCode.INVITE_CODE_INVALID);
      }
      return new Result(found, memberMapper.findCompanyName(found), "MEMBER", memberType);
    }
    GeneratedId generatedCompany = new GeneratedId();
    memberMapper.insertCompany(route.companyName(), generatedCompany);
    return new Result(generatedCompany.getId(), route.companyName(), "OWNER", memberType);
  }
}
