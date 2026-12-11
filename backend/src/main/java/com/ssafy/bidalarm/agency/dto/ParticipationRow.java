package com.ssafy.bidalarm.agency.dto;

import java.time.LocalDateTime;

/** 회사 참가 이력 한 줄. title이 null이면 bid_notice에 공고가 없다. FR-REVIEW-04.3 */
public record ParticipationRow(
    Long companyId, String agencyCode, String bidNo, String title, LocalDateTime openAt) {}
