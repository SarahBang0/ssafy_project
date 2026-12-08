package com.ssafy.bidalarm.follow.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 회사 카드 응답. FR-FOLLOW-01.9 */
public record CompanyCard(
    long companyId,
    String companyName,
    String industry,
    String regionName,
    String scale,
    Boolean directProduction,
    List<String> licenses,
    LocalDateTime joinedAt,
    int followerCount,
    int followingCount,
    boolean following) {}
