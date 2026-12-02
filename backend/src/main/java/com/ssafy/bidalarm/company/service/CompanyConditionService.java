package com.ssafy.bidalarm.company.service;

import com.ssafy.bidalarm.company.dto.CompanyBudgetRow;
import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.company.dto.CompanyConditionsRequest;
import com.ssafy.bidalarm.company.dto.CompanyKeywordRow;
import com.ssafy.bidalarm.company.mapper.CompanyConditionMapper;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.MemberInfo;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/** 회사 조건 조회. FR-USER-04.1 */
@Service
public class CompanyConditionService {

  private final MemberMapper memberMapper;
  private final CompanyConditionMapper conditionMapper;

  public CompanyConditionService(
      MemberMapper memberMapper, CompanyConditionMapper conditionMapper) {
    this.memberMapper = memberMapper;
    this.conditionMapper = conditionMapper;
  }

  /** FR-USER-04.4 (빈 껍데기). */
  public CompanyConditions saveConditions(long memberId, CompanyConditionsRequest request) {
    throw new UnsupportedOperationException();
  }

  public CompanyConditions getConditions(long memberId) {
    MemberInfo member = memberMapper.findActiveInfoById(memberId);
    if (member == null) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    long companyId = member.companyId();
    CompanyBudgetRow budget = conditionMapper.findBudget(companyId);
    List<String> include = new ArrayList<>();
    List<String> exclude = new ArrayList<>();
    for (CompanyKeywordRow row : conditionMapper.findKeywords(companyId)) {
      ("INCLUDE".equals(row.type()) ? include : exclude).add(row.keyword());
    }
    return new CompanyConditions(
        include,
        exclude,
        budget.budgetMin(),
        budget.budgetMax(),
        conditionMapper.findCategoryNames(companyId),
        budget.negotiationOnly());
  }
}
