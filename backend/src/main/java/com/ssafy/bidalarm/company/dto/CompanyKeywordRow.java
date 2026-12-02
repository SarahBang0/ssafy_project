package com.ssafy.bidalarm.company.dto;

/** 회사 키워드 한 행(type은 INCLUDE·EXCLUDE). FR-USER-04.1 */
public record CompanyKeywordRow(String type, String keyword) {}
