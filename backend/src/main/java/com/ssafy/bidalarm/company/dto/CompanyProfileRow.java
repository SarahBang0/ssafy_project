package com.ssafy.bidalarm.company.dto;

/** 회사 프로필 한 행. FR-USER-03.2, FR-BID-06.5 */
public record CompanyProfileRow(
    Long id,
    String name,
    String businessNo,
    String region,
    String industry,
    String scale,
    Boolean directProduction,
    String directProductionItems) {}
