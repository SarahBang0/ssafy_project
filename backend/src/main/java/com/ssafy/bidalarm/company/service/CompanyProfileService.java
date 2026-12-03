package com.ssafy.bidalarm.company.service;

import com.ssafy.bidalarm.company.dto.CompanyProfile;
import com.ssafy.bidalarm.company.dto.CompanyProfileInput;
import com.ssafy.bidalarm.company.dto.CompanyProfileRequest;
import com.ssafy.bidalarm.company.dto.CompanyProfileRow;
import com.ssafy.bidalarm.company.mapper.CompanyProfileMapper;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.MemberInfo;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import java.util.List;
import org.springframework.stereotype.Service;

/** 회사 프로필 조회·저장. FR-USER-03.2·03.4·03.5 */
@Service
public class CompanyProfileService {

  private final MemberMapper memberMapper;
  private final CompanyProfileMapper profileMapper;
  private final CompanyProfileValidator validator;

  public CompanyProfileService(
      MemberMapper memberMapper,
      CompanyProfileMapper profileMapper,
      CompanyProfileValidator validator) {
    this.memberMapper = memberMapper;
    this.profileMapper = profileMapper;
    this.validator = validator;
  }

  /** FR-USER-03.4 회사 프로필 저장. */
  public CompanyProfile saveProfile(long memberId, CompanyProfileRequest request) {
    MemberInfo member = memberMapper.findActiveInfoById(memberId);
    if (member == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    if (!"OWNER".equals(member.role())) {
      throw new BusinessException(ErrorCode.FORBIDDEN, "대표만 수정할 수 있어요");
    }
    if (request == null) {
      throw new BusinessException(ErrorCode.INVALID_INPUT);
    }
    CompanyProfileInput input = validator.validate(request);
    profileMapper.updateProfile(
        member.companyId(), input.name(), input.businessNo(), input.region(), input.industry());
    return getProfile(memberId);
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
