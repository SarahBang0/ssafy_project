package com.ssafy.bidalarm.company.dto;

/** 회사 예산·협상 조건 한 행. FR-USER-04.1 */
public record CompanyBudgetRow(Long budgetMin, Long budgetMax, boolean negotiationOnly) {}
