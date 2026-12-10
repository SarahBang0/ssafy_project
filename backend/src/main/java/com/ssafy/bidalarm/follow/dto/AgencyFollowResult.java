package com.ssafy.bidalarm.follow.dto;

/** 기관 팔로우 응답. FR-FOLLOW-03.2 */
public record AgencyFollowResult(boolean following, boolean alreadyFollowing) {}
