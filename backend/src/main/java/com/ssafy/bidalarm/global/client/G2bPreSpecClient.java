package com.ssafy.bidalarm.global.client;

import org.springframework.web.client.RestClient;

/** 조달청 사전규격 목록 Client (getPublicPrcureThngInfoServc). */
public class G2bPreSpecClient {

  public static final String DEFAULT_BASE_URL =
      "https://apis.data.go.kr/1230000/ao/HrcspSsstndrdInfoService";

  public G2bPreSpecClient(RestClient.Builder builder, String baseUrl, String serviceKey) {}

  public String baseUrl() {
    return null;
  }

  public G2bPreSpecPage fetchPage(String inqryBgnDt, String inqryEndDt, int pageNo, int numOfRows) {
    throw new UnsupportedOperationException("not implemented");
  }
}
