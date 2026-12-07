package com.ssafy.bidalarm.prespec.service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** 사전규격의 후보 본공고 번호들 중 연결할 하나를 고른다. FR-DATA-10.2 */
@Component
public class PreSpecNoticePicker {

  public Optional<String> pick(String bidNoticeNos, Map<String, LocalDateTime> firstNoticedAt) {
    throw new UnsupportedOperationException("FR-DATA-10.2 미구현");
  }
}
