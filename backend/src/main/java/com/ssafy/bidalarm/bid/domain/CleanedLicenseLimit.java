package com.ssafy.bidalarm.bid.domain;

import java.time.LocalDateTime;

/** 정제를 마친 면허 제한 한 행 (FR-DATA-07.3). */
public record CleanedLicenseLimit(
    String bidNo,
    String bidOrd,
    Integer groupNo,
    Integer limitNo,
    String licenseCode,
    String licenseName,
    String permittedIndustries,
    LocalDateTime registeredAt) {

  public boolean hasRequired() {
    return bidNo != null && bidOrd != null && groupNo != null && limitNo != null;
  }
}
