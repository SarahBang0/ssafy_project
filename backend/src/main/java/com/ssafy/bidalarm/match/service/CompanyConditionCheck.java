package com.ssafy.bidalarm.match.service;

import com.ssafy.bidalarm.company.dto.CompanyConditions;
import java.util.List;

/** 회사 조건이 모두 비었는지 확인한다. 공고·사전규격 맞춤 조회가 같이 쓴다. */
final class CompanyConditionCheck {

  private CompanyConditionCheck() {}

  static boolean isEmpty(CompanyConditions c) {
    return isBlank(c.includeKeywords())
        && isBlank(c.excludeKeywords())
        && isBlank(c.categories())
        && c.budgetMin() == null
        && c.budgetMax() == null
        && !c.negotiationOnly();
  }

  private static boolean isBlank(List<String> list) {
    return list == null || list.isEmpty();
  }
}
