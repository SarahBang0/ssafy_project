package com.ssafy.bidalarm.agency.dto;

import java.time.LocalDateTime;

/** 기관 상세 응답. FR-REVIEW-01.2·01.3 */
public record AgencyDetail(
    String agencyCode,
    String agencyName,
    AgencyReviewSummary reviewSummary,
    AgencyBidList openBids,
    AgencyBidList recentBids,
    long recentYearBidCount,
    LocalDateTime collectedAt,
    boolean following) {

  /**
   * 매퍼 findByCode가 코드·이름만 읽어서 필요하다. 서비스가 늘 두 목록을 채워 돌려주므로 WatchedBidMarker.mark(AgencyDetail)는
   * null을 가정하지 않는다.
   */
  public AgencyDetail(String agencyCode, String agencyName) {
    this(agencyCode, agencyName, null, null, null, 0, null, false);
  }
}
