package com.ssafy.bidalarm.company.dto;

import java.util.List;

/** 회사 프로필 응답. FR-USER-03.2 */
public record CompanyProfile(
    Long id,
    String name,
    String businessNo,
    String region,
    String industry,
    String scale,
    Boolean directProduction,
    String directProductionItems,
    List<License> licenses) {}
