package com.ssafy.bidalarm.agency.dto;

/** 기관 상세 응답. FR-REVIEW-01.2·01.3 */
public record AgencyDetail(
    String agencyCode, String agencyName, AgencyBidList openBids, AgencyBidList recentBids) {

  /** 매퍼가 코드·이름만 채울 때 쓴다. 공고 목록은 서비스가 채운다. */
  public AgencyDetail(String agencyCode, String agencyName) {
    this(agencyCode, agencyName, null, null);
  }
}
