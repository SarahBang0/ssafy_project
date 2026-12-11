package com.ssafy.bidalarm.company.service;

import com.ssafy.bidalarm.company.dto.CompanyMemberItem;
import com.ssafy.bidalarm.company.mapper.CompanyProfileMapper;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.MemberInfo;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.stereotype.Service;

/** 우리 회사 구성원 목록. FR-USER-07.19 */
@Service
public class CompanyMemberService {

  private static final ZoneOffset KST = ZoneOffset.ofHours(9);

  private final MemberMapper memberMapper;
  private final CompanyProfileMapper companyMapper;

  public CompanyMemberService(MemberMapper memberMapper, CompanyProfileMapper companyMapper) {
    this.memberMapper = memberMapper;
    this.companyMapper = companyMapper;
  }

  public List<CompanyMemberItem> list(long memberId) {
    MemberInfo member = memberMapper.findActiveInfoById(memberId);
    if (member == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    if (!"COMPANY".equals(memberMapper.findActiveMemberTypeById(memberId))) {
      throw new BusinessException(ErrorCode.FORBIDDEN, "기업 회원만 구성원 목록을 볼 수 있어요");
    }
    return companyMapper.findActiveMembers(member.companyId()).stream()
        .map(r -> new CompanyMemberItem(r.id(), r.name(), r.role(), r.joinedAt().atOffset(KST)))
        .toList();
  }
}
