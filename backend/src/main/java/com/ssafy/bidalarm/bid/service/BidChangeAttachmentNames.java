package com.ssafy.bidalarm.bid.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.global.parse.G2bValues;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** 원문(raw_json)에서 주소가 있는 첨부의 이름만 순서대로 읽는다 (FR-DATA-06.3). */
@Component
public class BidChangeAttachmentNames {

  private static final int MAX_ATTACHMENTS = 10;

  private final ObjectMapper objectMapper;

  public BidChangeAttachmentNames(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  public List<String> read(String rawJson) {
    JsonNode root;
    try {
      root = rawJson == null ? null : objectMapper.readTree(rawJson);
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("첨부 원문을 읽을 수 없습니다", e);
    }
    if (root == null || !root.isObject()) {
      throw new IllegalStateException("첨부 원문이 JSON 객체가 아닙니다");
    }
    List<String> names = new ArrayList<>();
    for (int n = 1; n <= MAX_ATTACHMENTS; n++) {
      if (text(root, "ntceSpecDocUrl" + n) != null) {
        names.add(text(root, "ntceSpecFileNm" + n));
      }
    }
    return names;
  }

  private static String text(JsonNode root, String field) {
    JsonNode node = root.get(field);
    return node != null && node.isTextual() ? G2bValues.text(node.asText()) : null;
  }
}
