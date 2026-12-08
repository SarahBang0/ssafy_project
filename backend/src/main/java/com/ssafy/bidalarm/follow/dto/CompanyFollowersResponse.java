package com.ssafy.bidalarm.follow.dto;

import java.util.List;

/** 회사 팔로워 목록 한 쪽. FR-FOLLOW-01.12 */
public record CompanyFollowersResponse(
    List<CompanyFollowerItem> items, int page, int size, long totalCount) {}
