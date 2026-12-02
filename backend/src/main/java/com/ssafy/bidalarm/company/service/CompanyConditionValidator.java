package com.ssafy.bidalarm.company.service;

import com.ssafy.bidalarm.company.dto.CleanKeywords;
import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.company.dto.CompanyConditionsRequest;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.util.List;

public final class CompanyConditionValidator {

  private static final String BUDGET_NEGATIVE_MESSAGE = "예산은 0원 이상으로 넣어 주세요";
  private static final String BUDGET_RANGE_MESSAGE = "예산 하한이 상한보다 클 수 없어요";

  private CompanyConditionValidator() {}

  public static CompanyConditions validate(CompanyConditionsRequest request) {
    CleanKeywords keywords =
        ConditionTextCleaner.cleanKeywords(request.includeKeywords(), request.excludeKeywords());
    Long min = request.budgetMin();
    Long max = request.budgetMax();
    if ((min != null && min < 0) || (max != null && max < 0)) {
      throw new BusinessException(ErrorCode.INVALID_INPUT, BUDGET_NEGATIVE_MESSAGE);
    }
    if (min != null && max != null && min > max) {
      throw new BusinessException(ErrorCode.INVALID_INPUT, BUDGET_RANGE_MESSAGE);
    }
    List<String> categories = ConditionTextCleaner.cleanCategories(request.categories());
    boolean negotiationOnly = Boolean.TRUE.equals(request.negotiationOnly());
    return new CompanyConditions(
        keywords.include(), keywords.exclude(), min, max, categories, negotiationOnly);
  }
}
