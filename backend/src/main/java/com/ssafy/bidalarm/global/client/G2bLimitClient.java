package com.ssafy.bidalarm.global.client;

import org.springframework.web.client.RestClient;

/** 조달청 입찰공고 제한 Client (지역·면허). FR-DATA-07.1 */
public class G2bLimitClient {

  public G2bLimitClient(
      RestClient.Builder builder, G2bClientProperties properties, String serviceKey) {}

  /** 참가가능지역 한 쪽 조회 (getBidPblancListInfoPrtcptPsblRgn). */
  public G2bLimitPage fetchRegionPage(
      String inqryBgnDt, String inqryEndDt, int pageNo, int numOfRows) {
    throw new UnsupportedOperationException("FR-DATA-07.1 미구현");
  }

  /** 면허제한 한 쪽 조회 (getBidPblancListInfoLicenseLimit). */
  public G2bLimitPage fetchLicensePage(
      String inqryBgnDt, String inqryEndDt, int pageNo, int numOfRows) {
    throw new UnsupportedOperationException("FR-DATA-07.1 미구현");
  }
}
