package com.ssafy.bidalarm.company.mapper;

import com.ssafy.bidalarm.company.dto.CompanyBudgetRow;
import com.ssafy.bidalarm.company.dto.CompanyKeywordRow;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 회사 조건 조회. FR-USER-04.1 */
@Mapper
public interface CompanyConditionMapper {

  CompanyBudgetRow findBudget(@Param("companyId") long companyId);

  /** INCLUDE·EXCLUDE 함께, id 오름차순. */
  List<CompanyKeywordRow> findKeywords(@Param("companyId") long companyId);

  /** id 오름차순. */
  List<String> findCategoryNames(@Param("companyId") long companyId);

  /** FR-USER-04.4 예산·협상 갱신. */
  int updateBudget(
      @Param("companyId") long companyId,
      @Param("budgetMin") Long budgetMin,
      @Param("budgetMax") Long budgetMax,
      @Param("negotiationOnly") boolean negotiationOnly);

  int deleteKeywords(@Param("companyId") long companyId);

  int deleteCategories(@Param("companyId") long companyId);

  int insertKeyword(
      @Param("companyId") long companyId,
      @Param("type") String type,
      @Param("keyword") String keyword);

  int insertCategory(
      @Param("companyId") long companyId, @Param("categoryName") String categoryName);
}
