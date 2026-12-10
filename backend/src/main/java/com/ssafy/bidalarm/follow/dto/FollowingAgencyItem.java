package com.ssafy.bidalarm.follow.dto;

import java.time.LocalDateTime;

/** 내가 팔로우한 기관 목록의 한 줄. FR-FOLLOW-03.1 */
public record FollowingAgencyItem(String agencyCode, String agencyName, LocalDateTime followedAt) {}
