package com.ssafy.bidalarm.bid.domain;

import java.util.List;

/** 지역 판정 결과 (FR-BID-06.1). */
public record RegionJudgement(
    QualificationStatus status, List<String> limits, List<QualificationReason> reasons) {}
