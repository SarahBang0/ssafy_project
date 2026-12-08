package com.ssafy.bidalarm.follow.dto;

import java.time.LocalDateTime;

/** 회사 카드용 회사 행. FR-FOLLOW-01.9 */
public record CompanyCardRow(
    long id,
    String name,
    String industry,
    String region,
    String scale,
    Boolean directProduction,
    LocalDateTime createdAt) {}
