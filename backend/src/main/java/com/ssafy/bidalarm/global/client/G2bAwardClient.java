package com.ssafy.bidalarm.global.client;

import java.util.List;
import org.springframework.web.client.RestClient;

/** 조달청 개찰결과 Client (getOpengResultListInfoOpengCompt). 투찰 업체 번호만 돌려준다. */
public class G2bAwardClient {

  public static final String DEFAULT_BASE_URL =
      "https://apis.data.go.kr/1230000/as/ScsbidInfoService";

  private final RestClient restClient;
  private final String baseUrl;
  private final String serviceKey;

  public G2bAwardClient(RestClient.Builder builder, String baseUrl, String serviceKey) {
    this.restClient = builder.build();
    this.baseUrl = baseUrl;
    this.serviceKey = serviceKey;
  }

  public String baseUrl() {
    return baseUrl;
  }

  /** 공고의 투찰 업체 사업자번호(하이픈 없는 10자리) 목록. 나온 순서, 중복 없음. */
  public List<String> fetchBidderBiznos(String bidNo) {
    throw new UnsupportedOperationException();
  }
}
