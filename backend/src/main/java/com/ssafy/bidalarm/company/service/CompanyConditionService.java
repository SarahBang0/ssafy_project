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
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 회사 조건 조회·저장. FR-USER-04.1·04.4 */
@Service
public class CompanyConditionService {

  private final MemberMapper memberMapper;
  private final CompanyConditionMapper conditionMapper;
  private final TransactionTemplate transactionTemplate;

  public CompanyConditionService(
      MemberMapper memberMapper,
      CompanyConditionMapper conditionMapper,
      PlatformTransactionManager transactionManager) {
    this.memberMapper = memberMapper;
    this.conditionMapper = conditionMapper;
    this.transactionTemplate = new TransactionTemplate(transactionManager);
  }

  /** FR-USER-04.4 회사 조건 저장 (통째 교체). */
  public CompanyConditions saveConditions(long memberId, CompanyConditionsRequest request) {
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
    CompanyConditions clean = CompanyConditionValidator.validate(request);
    long companyId = member.companyId();
    try {
      transactionTemplate.executeWithoutResult(status -> replace(companyId, clean));
    } catch (DuplicateKeyException e) {
      throw new BusinessException(ErrorCode.INVALID_INPUT, "같은 키워드가 들어 있어요");
    }
    return getConditions(memberId);
  }

  private void replace(long companyId, CompanyConditions clean) {
    conditionMapper.updateBudget(
        companyId, clean.budgetMin(), clean.budgetMax(), clean.negotiationOnly());
    conditionMapper.deleteKeywords(companyId);
    conditionMapper.deleteCategories(companyId);
    for (String keyword : clean.includeKeywords()) {
      conditionMapper.insertKeyword(companyId, "INCLUDE", keyword);
    }
    for (String keyword : clean.excludeKeywords()) {
      conditionMapper.insertKeyword(companyId, "EXCLUDE", keyword);
    }
    for (String category : clean.categories()) {
      conditionMapper.insertCategory(companyId, category);
    }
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
