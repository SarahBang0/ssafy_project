package com.ssafy.bidalarm.company.dto;

public record CompanyProfileInput(
    String name,
    String businessNo,
    String region,
    String industry,
    String scale,
    Boolean directProduction,
    String directProductionItems) {}
