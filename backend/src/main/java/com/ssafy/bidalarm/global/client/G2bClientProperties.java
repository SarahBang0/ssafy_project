package com.ssafy.bidalarm.global.client;

import java.time.Duration;

/** 조달청 Client 설정값 (주소·타임아웃). FR-DATA-01.2 */
public record G2bClientProperties(String baseUrl, Duration connectTimeout, Duration readTimeout) {

  /** 기본값. 껍데기: 아직 비어 있음 (FR-DATA-01.2 미구현). */
  public static G2bClientProperties defaults() {
    return new G2bClientProperties(null, null, null);
  }
}
