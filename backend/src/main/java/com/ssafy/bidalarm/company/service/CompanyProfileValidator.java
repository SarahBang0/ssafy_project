package com.ssafy.bidalarm.company.service;

import com.ssafy.bidalarm.company.dto.CompanyProfileInput;
import com.ssafy.bidalarm.company.dto.CompanyProfileRequest;
import com.ssafy.bidalarm.member.service.MemberInputValidator;
import org.springframework.stereotype.Component;

@Component
public class CompanyProfileValidator {

  public CompanyProfileValidator(
      MemberInputValidator memberInputValidator, RegionCatalog regionCatalog) {}

  public CompanyProfileInput validate(CompanyProfileRequest request) {
    throw new UnsupportedOperationException("FR-USER-03.3 미구현");
  }
}
