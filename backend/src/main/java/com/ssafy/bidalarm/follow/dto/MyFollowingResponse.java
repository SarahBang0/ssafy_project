package com.ssafy.bidalarm.follow.dto;

import java.util.List;

/** 내 팔로잉 목록 한 쪽. FR-FOLLOW-01.13 */
public record MyFollowingResponse(
    List<CompanyFollowerItem> items, int page, int size, long totalCount) {}
