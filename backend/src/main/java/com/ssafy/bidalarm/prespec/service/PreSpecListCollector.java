package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.global.client.G2bPreSpecClient;

/** 한 구간(inqryBgnDt~inqryEndDt)의 사전규격 목록을 999건씩 끝 페이지까지 받는다. */
public class PreSpecListCollector {

  private final G2bPreSpecClient client;

  public PreSpecListCollector(G2bPreSpecClient client) {
    this.client = client;
  }

  public CollectedPreSpecs collect(String inqryBgnDt, String inqryEndDt) {
    throw new UnsupportedOperationException("미구현");
  }
}
