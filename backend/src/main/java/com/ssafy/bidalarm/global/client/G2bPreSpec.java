package com.ssafy.bidalarm.global.client;

import java.util.Map;

/** 사전규격 한 건: 받은 그대로의 필드 + 원문 JSON. */
public record G2bPreSpec(Map<String, String> fields, String rawJson) {

  public String bfSpecRgstNo() {
    return fields.get("bfSpecRgstNo");
  }
}
