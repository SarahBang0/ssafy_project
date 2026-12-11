package com.ssafy.bidalarm.agency.dto;

/** 리뷰 쓴 회사가 이 기관 공고에 참가했다는 배지. otherCount는 배지 공고 말고 더 있는 이력 수. FR-REVIEW-04.3 */
public record ReviewParticipation(String bidNo, String bidTitle, int otherCount) {}
