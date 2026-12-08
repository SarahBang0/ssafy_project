package com.ssafy.bidalarm.bid.dto;

import com.ssafy.bidalarm.bid.domain.LicenseGroup;
import com.ssafy.bidalarm.bid.domain.QualificationReason;
import com.ssafy.bidalarm.bid.domain.QualificationStatus;
import java.util.List;

/** 공고 참가 자격 판정 응답. FR-BID-06.4 */
public record BidQualificationResponse(
    String bidNoticeNo,
    String bidNoticeOrd,
    boolean canceled,
    QualificationStatus status,
    RegionPart region,
    LicensePart license,
    String collectedAt) {

  public record RegionPart(
      QualificationStatus status, List<String> limits, List<QualificationReason> reasons) {}

  public record LicensePart(
      QualificationStatus status, List<LicenseGroup> groups, List<QualificationReason> reasons) {}
}
