package com.ssafy.bidalarm.bid.domain;

/** 면허 제한 한 행. FR-BID-06.3 */
public record LicenseLimitRow(
    int groupNo, int limitNo, String code, String name, String permittedIndustries) {}
