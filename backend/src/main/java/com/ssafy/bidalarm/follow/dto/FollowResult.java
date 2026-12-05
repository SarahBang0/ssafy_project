package com.ssafy.bidalarm.follow.dto;

/** 회사 팔로우 응답. FR-FOLLOW-01.2 */
public record FollowResult(boolean following, boolean alreadyFollowing, int followerCount) {}
