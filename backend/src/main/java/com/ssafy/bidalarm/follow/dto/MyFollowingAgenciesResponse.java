package com.ssafy.bidalarm.follow.dto;

import java.util.List;

/** 내가 팔로우한 기관 목록 한 쪽. FR-FOLLOW-03.5 */
public record MyFollowingAgenciesResponse(
    List<FollowingAgencyItem> items, int page, int size, long totalCount) {}
