package com.ssafy.bidalarm.global.client;

import org.springframework.web.client.RestClient;

/** 조달청 입찰공고 목록 Client (getBidPblancListInfoServc). */
public class G2bBidClient {

  public G2bBidClient(
      RestClient.Builder builder, G2bClientProperties properties, String serviceKey) {}

  /** 한 쪽 조회. inqryBgnDt·inqryEndDt는 YYYYMMDDHHMM. */
  public G2bBidPage fetchPage(String inqryBgnDt, String inqryEndDt, int pageNo, int numOfRows) {
    throw new UnsupportedOperationException("FR-DATA-01.2 미구현");
  }
}
