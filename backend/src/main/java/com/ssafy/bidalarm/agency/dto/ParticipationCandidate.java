package com.ssafy.bidalarm.agency.dto;

import java.time.LocalDateTime;

/** FR-REVIEW-04.4 고를 공고 한 줄. verified는 우리 회사 참가 이력에 있는지. */
public record ParticipationCandidate(
    String bidNo, String bidTitle, LocalDateTime openAt, boolean verified) {}
