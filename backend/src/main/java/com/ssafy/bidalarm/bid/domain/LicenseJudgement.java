package com.ssafy.bidalarm.bid.domain;

import java.util.List;

/** 면허 판정 결과. FR-BID-06.2 */
public record LicenseJudgement(
    QualificationStatus status, List<LicenseGroup> groups, List<QualificationReason> reasons) {}
