package com.ssafy.bidalarm.global.client;

import java.time.Duration;

/** 조달청 Client 설정값 (주소·타임아웃). FR-DATA-01.2 */
public record G2bClientProperties(String baseUrl, Duration connectTimeout, Duration readTimeout) {

  /** 기본값: 조달청 주소, 연결 5초, 응답 30초. */
  public static G2bClientProperties defaults() {
    return new G2bClientProperties(
        "https://apis.data.go.kr/1230000/ad/BidPublicInfoService",
        Duration.ofSeconds(5),
        Duration.ofSeconds(30));
  }
}
