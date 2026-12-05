package com.ssafy.bidalarm.follow.dto;

/** 회사 팔로우 취소 응답. FR-FOLLOW-01.3 */
public record UnfollowResult(boolean following, int followerCount) {}
