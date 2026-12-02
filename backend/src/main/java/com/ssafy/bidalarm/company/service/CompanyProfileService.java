package com.ssafy.bidalarm.company.service;

import com.ssafy.bidalarm.company.dto.CompanyProfile;
import com.ssafy.bidalarm.company.dto.CompanyProfileRow;
import com.ssafy.bidalarm.company.mapper.CompanyProfileMapper;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.MemberInfo;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import java.util.List;
import org.springframework.stereotype.Service;

/** 회사 프로필 조회. FR-USER-03.2 */
@Service
public class CompanyProfileService {

  private final MemberMapper memberMapper;
  private final CompanyProfileMapper profileMapper;

  public CompanyProfileService(MemberMapper memberMapper, CompanyProfileMapper profileMapper) {
    this.memberMapper = memberMapper;
    this.profileMapper = profileMapper;
  }

  public CompanyProfile getProfile(long memberId) {
    MemberInfo member = memberMapper.findActiveInfoById(memberId);
    if (member == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    CompanyProfileRow row = profileMapper.findProfile(member.companyId());
    return new CompanyProfile(
        row.id(), row.name(), row.businessNo(), row.region(), row.industry(), List.of());
  }
}
