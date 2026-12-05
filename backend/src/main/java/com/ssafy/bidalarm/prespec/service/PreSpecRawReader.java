package com.ssafy.bidalarm.prespec.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import com.ssafy.bidalarm.prespec.dto.PreSpecRawValues;
import java.util.List;
import org.springframework.stereotype.Component;

/** 사전규격 raw_json에서 첨부·납품기한을 읽는다. FR-PRESPEC-01.3 (빈 몸체) */
@Component
public class PreSpecRawReader {

  private final ObjectMapper objectMapper;

  public PreSpecRawReader(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  public PreSpecRawValues read(CleanedPreSpec row) {
    return new PreSpecRawValues(List.of(), null, null);
  }
}
