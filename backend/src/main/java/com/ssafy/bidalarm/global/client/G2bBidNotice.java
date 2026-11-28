package com.ssafy.bidalarm.global.client;

import java.util.Map;

/** 공고 한 건: 받은 그대로의 필드 + 원문 JSON. */
public record G2bBidNotice(Map<String, String> fields, String rawJson) {

  public String bidNtceNo() {
    throw new UnsupportedOperationException("FR-DATA-01.2 미구현");
  }

  public String bidNtceOrd() {
    throw new UnsupportedOperationException("FR-DATA-01.2 미구현");
  }
}
