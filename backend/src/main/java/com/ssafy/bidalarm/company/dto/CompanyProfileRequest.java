package com.ssafy.bidalarm.company.dto;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;

/** 회사 프로필 저장 요청. 규모·직접생산은 타입을 직접 가려 받으려고 JsonNode로 둔다. FR-BID-06.5 */
public record CompanyProfileRequest(
    String name,
    String businessNo,
    String region,
    String industry,
    List<License> licenses,
    JsonNode scale,
    JsonNode directProduction,
    String directProductionItems) {

  public CompanyProfileRequest(
      String name, String businessNo, String region, String industry, List<License> licenses) {
    this(name, businessNo, region, industry, licenses, null, null, null);
  }
}
