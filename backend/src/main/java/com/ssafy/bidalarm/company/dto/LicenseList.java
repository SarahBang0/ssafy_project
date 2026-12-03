package com.ssafy.bidalarm.company.dto;

import java.util.List;

/** 면허 검색 응답 data. FR-USER-03.6 */
public record LicenseList(List<License> licenses) {}
