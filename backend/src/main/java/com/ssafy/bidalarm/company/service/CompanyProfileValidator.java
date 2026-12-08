package com.ssafy.bidalarm.company.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.ssafy.bidalarm.company.dto.CompanyProfileInput;
import com.ssafy.bidalarm.company.dto.CompanyProfileRequest;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.service.MemberInputValidator;
import java.util.Set;
import org.springframework.stereotype.Component;

/** 회사 프로필 입력 정리·검사. FR-USER-03.3 */
@Component
public class CompanyProfileValidator {

  private static final String BUSINESS_NO_MSG = "사업자번호는 숫자 10자리로 입력해 주세요";
  private static final String REGION_MSG = "소재 지역은 목록에서 골라 주세요";
  private static final String INDUSTRY_MSG = "업종은 100자까지 입력할 수 있어요";

  private static final String SCALE_MSG = "기업 규모는 목록에서 골라 주세요";
  private static final String DIRECT_MSG = "직접생산 여부는 예·아니오로 골라 주세요";
  private static final String ITEMS_MSG = "직접생산 품목은 200자까지 입력할 수 있어요";
  private static final int ITEMS_MAX = 200;
  private static final Set<String> SCALES = Set.of("SMALL", "SME", "MIDDLE", "LARGE");

  private final MemberInputValidator memberInputValidator;
  private final RegionCatalog regionCatalog;

  public CompanyProfileValidator(
      MemberInputValidator memberInputValidator, RegionCatalog regionCatalog) {
    this.memberInputValidator = memberInputValidator;
    this.regionCatalog = regionCatalog;
  }

  public CompanyProfileInput validate(CompanyProfileRequest request) {
    String name = memberInputValidator.normalizeCompanyName(request.name());
    String businessNo = businessNo(request.businessNo());
    String region = region(request.region());
    String industry = industry(request.industry());
    String scale = scale(request.scale());
    Boolean directProduction = directProduction(request.directProduction());
    String directProductionItems = directProductionItems(request.directProductionItems());
    return new CompanyProfileInput(
        name, businessNo, region, industry, scale, directProduction, directProductionItems);
  }

  private String directProductionItems(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    String trimmed = raw.strip();
    if (trimmed.codePointCount(0, trimmed.length()) > ITEMS_MAX) {
      throw invalid(ITEMS_MSG);
    }
    return trimmed;
  }

  private String scale(JsonNode node) {
    if (node == null || node.isNull()) {
      return null;
    }
    if (!node.isTextual() || !SCALES.contains(node.asText())) {
      throw invalid(SCALE_MSG);
    }
    return node.asText();
  }

  private Boolean directProduction(JsonNode node) {
    if (node == null || node.isNull()) {
      return null;
    }
    if (!node.isBoolean()) {
      throw invalid(DIRECT_MSG);
    }
    return node.asBoolean();
  }

  private String businessNo(String raw) {
    String value = blankToNull(raw);
    if (value == null) {
      return null;
    }
    value = value.replace("-", "");
    if (value.isEmpty()) {
      return null;
    }
    if (value.length() != 10 || !value.chars().allMatch(c -> c >= '0' && c <= '9')) {
      throw invalid(BUSINESS_NO_MSG);
    }
    return value;
  }

  private String region(String raw) {
    String value = blankToNull(raw);
    if (value != null && !regionCatalog.contains(value)) {
      throw invalid(REGION_MSG);
    }
    return value;
  }

  private String industry(String raw) {
    String value = blankToNull(raw);
    if (value != null && value.codePointCount(0, value.length()) > 100) {
      throw invalid(INDUSTRY_MSG);
    }
    return value;
  }

  private String blankToNull(String raw) {
    if (raw == null) {
      return null;
    }
    String value = raw.strip();
    return value.isEmpty() ? null : value;
  }

  private BusinessException invalid(String message) {
    return new BusinessException(ErrorCode.INVALID_INPUT, message);
  }
}
