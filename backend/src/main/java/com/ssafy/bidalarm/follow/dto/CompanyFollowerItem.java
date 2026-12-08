package com.ssafy.bidalarm.follow.dto;

import java.time.LocalDateTime;

/** 회사 팔로워 목록의 한 줄(팔로워 회사 단위). FR-FOLLOW-01.12 */
public record CompanyFollowerItem(
    long companyId,
    String companyName,
    String industry,
    String regionName,
    boolean following,
    LocalDateTime followedAt,
    String latestPostTitle) {}
