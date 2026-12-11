package com.ssafy.bidalarm.company.service;

import com.ssafy.bidalarm.company.dto.CompanyProfile;
import com.ssafy.bidalarm.company.dto.CompanyProfileInput;
import com.ssafy.bidalarm.company.dto.CompanyProfileRequest;
import com.ssafy.bidalarm.company.dto.CompanyProfileRow;
import com.ssafy.bidalarm.company.dto.License;
import com.ssafy.bidalarm.company.mapper.CompanyProfileMapper;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.MemberInfo;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import java.util.List;
import java.util.Objects;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 회사 프로필 조회·저장. FR-USER-03.2·03.4·03.5·03.8 */
@Service
public class CompanyProfileService {

  private final MemberMapper memberMapper;
  private final CompanyProfileMapper profileMapper;
  private final CompanyProfileValidator validator;
  private final LicenseValidator licenseValidator;
  private final TransactionTemplate transactionTemplate;

  public CompanyProfileService(
      MemberMapper memberMapper,
      CompanyProfileMapper profileMapper,
      CompanyProfileValidator validator,
      LicenseValidator licenseValidator,
      PlatformTransactionManager transactionManager) {
    this.memberMapper = memberMapper;
    this.profileMapper = profileMapper;
    this.validator = validator;
    this.licenseValidator = licenseValidator;
    this.transactionTemplate = new TransactionTemplate(transactionManager);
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
    List<License> licenses = licenseValidator.validate(request.licenses());
    long companyId = member.companyId();
    if (input.businessNo() != null
        && profileMapper.countOtherBusinessNo(companyId, input.businessNo()) > 0) {
      throw new BusinessException(ErrorCode.BUSINESS_NO_DUPLICATED);
    }
    try {
      transactionTemplate.executeWithoutResult(status -> replace(companyId, input, licenses));
    } catch (DuplicateKeyException e) {
      String message = e.getMessage() == null ? "" : e.getMessage().toLowerCase();
      if (message.contains("uk_company_business_no")) {
        throw new BusinessException(ErrorCode.BUSINESS_NO_DUPLICATED);
      }
      throw new BusinessException(ErrorCode.INVALID_INPUT, "같은 면허가 들어 있어요");
    }
    return getProfile(memberId);
  }

  private void replace(long companyId, CompanyProfileInput input, List<License> licenses) {
    String previousBusinessNo = profileMapper.findBusinessNo(companyId);
    if (!Objects.equals(previousBusinessNo, input.businessNo())) {
      profileMapper.deleteBidParticipation(companyId);
    }
    profileMapper.updateProfile(
        companyId,
        input.name(),
        input.businessNo(),
        input.region(),
        input.industry(),
        input.scale(),
        input.directProduction(),
        input.directProductionItems());
    profileMapper.deleteLicenses(companyId);
    for (License license : licenses) {
      profileMapper.insertLicense(companyId, license.code(), license.name());
    }
  }

  public CompanyProfile getProfile(long memberId) {
    MemberInfo member = memberMapper.findActiveInfoById(memberId);
    if (member == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    CompanyProfileRow row = profileMapper.findProfile(member.companyId());
    return new CompanyProfile(
        row.id(),
        row.name(),
        row.businessNo(),
        row.region(),
        row.industry(),
        row.scale(),
        row.directProduction(),
        row.directProductionItems(),
        profileMapper.findLicenses(member.companyId()));
  }
}
