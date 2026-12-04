package com.ssafy.bidalarm.bid.domain;

import java.util.List;

/** 정제를 마친 지역·면허 제한 목록 (FR-DATA-07.3). */
public record CleanedLimits(List<CleanedRegionLimit> regions, List<CleanedLicenseLimit> licenses) {}
