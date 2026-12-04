package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.global.client.G2bLimitClient;
import com.ssafy.bidalarm.global.client.G2bRetryPolicy;
import com.ssafy.bidalarm.global.client.RetryCounter;

/** 한 구간의 지역·면허 제한을 999건씩 끝 페이지까지 받는다. FR-DATA-07.2 */
public class LimitListCollector {

  public LimitListCollector(G2bLimitClient client, G2bRetryPolicy retryPolicy) {
    // 빈 껍데기
  }

  public CollectedLimits collect(String inqryBgnDt, String inqryEndDt, RetryCounter counter) {
    throw new UnsupportedOperationException("FR-DATA-07.2 미구현");
  }
}
