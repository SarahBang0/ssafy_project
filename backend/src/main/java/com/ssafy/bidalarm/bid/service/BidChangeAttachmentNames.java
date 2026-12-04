package com.ssafy.bidalarm.bid.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.stereotype.Component;

/** 원문(raw_json)에서 주소가 있는 첨부의 이름만 순서대로 읽는다 (FR-DATA-06.3). */
@Component
public class BidChangeAttachmentNames {

  public BidChangeAttachmentNames(ObjectMapper objectMapper) {}

  public List<String> read(String rawJson) {
    throw new UnsupportedOperationException("FR-DATA-06.3 미구현");
  }
}
