package com.ssafy.bidalarm.bid.domain;

import java.util.List;

/** 면허 제한 묶음 (묶음 안은 모두 필요). FR-BID-06.2 */
public record LicenseGroup(int groupNo, List<LicenseItem> licenses) {}
