package com.ssafy.bidalarm.company.dto;

import java.util.List;

public record CompanyConditionsRequest(
    List<String> includeKeywords,
    List<String> excludeKeywords,
    Long budgetMin,
    Long budgetMax,
    List<String> categories,
    Boolean negotiationOnly) {}
