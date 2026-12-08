package com.ssafy.bidalarm.bid.domain;

import java.util.List;

/** 공고 한 건의 지역·면허 제한 읽기 결과. FR-BID-06.3 */
public record BidLimits(
    LimitState regionState,
    List<String> regionNames,
    LimitState licenseState,
    List<LicenseLimitRow> licenseRows) {}
