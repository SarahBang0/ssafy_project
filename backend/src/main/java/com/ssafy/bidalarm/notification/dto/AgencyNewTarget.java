package com.ssafy.bidalarm.notification.dto;

/** 기관 새 공고 알림 대상 (회원, 공고) 한 쌍. FR-FOLLOW-03.7 */
public record AgencyNewTarget(long memberId, String bidNo) {}
