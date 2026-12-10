package com.ssafy.bidalarm.company.service;

import com.ssafy.bidalarm.company.mapper.CompanyProfileMapper;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.MemberInfo;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/** 대표의 초대 코드 보기·재발급. FR-USER-07.2 */
@Service
public class CompanyInviteCodeService {

  private static final int MAX_ATTEMPTS = 5;

  private final MemberMapper memberMapper;
  private final CompanyProfileMapper companyMapper;
  private final InviteCodeGenerator generator;

  public CompanyInviteCodeService(
      MemberMapper memberMapper,
      CompanyProfileMapper companyMapper,
      InviteCodeGenerator generator) {
    this.memberMapper = memberMapper;
    this.companyMapper = companyMapper;
    this.generator = generator;
  }

  public String getOrCreate(long memberId) {
    long companyId = requireCompanyOwner(memberId);
    String saved = companyMapper.findInviteCode(companyId);
    if (saved != null) {
      return saved;
    }
    for (int i = 0; i < MAX_ATTEMPTS; i++) {
      String code = generator.next();
      try {
        if (companyMapper.updateInviteCodeIfAbsent(companyId, code) == 0) {
          return companyMapper.findInviteCode(companyId);
        }
        return code;
      } catch (DuplicateKeyException e) {
        // 다른 회사 코드와 겹침: 다시 뽑는다
      }
    }
    throw new BusinessException(ErrorCode.INTERNAL_ERROR);
  }

  public String reissue(long memberId) {
    long companyId = requireCompanyOwner(memberId);
    for (int i = 0; i < MAX_ATTEMPTS; i++) {
      String code = generator.next();
      try {
        companyMapper.updateInviteCode(companyId, code);
        return code;
      } catch (DuplicateKeyException e) {
        // 다른 회사 코드와 겹침: 다시 뽑는다
      }
    }
    throw new BusinessException(ErrorCode.INTERNAL_ERROR);
  }

  private long requireCompanyOwner(long memberId) {
    MemberInfo member = memberMapper.findActiveInfoById(memberId);
    if (member == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    if (!"OWNER".equals(member.role())
        || !"COMPANY".equals(memberMapper.findActiveMemberTypeById(memberId))) {
      throw new BusinessException(ErrorCode.FORBIDDEN, "기업 대표만 초대 코드를 볼 수 있어요");
    }
    return member.companyId();
  }
}
