package com.ssafy.bidalarm.prespec.service;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** 사전규격의 후보 본공고 번호들 중 연결할 하나를 고른다. FR-DATA-10.2 */
@Component
public class PreSpecNoticePicker {

  /** 쉼표로 나눠 공백을 떼고 빈 조각을 뺀 후보 번호들. */
  static List<String> candidates(String bidNoticeNos) {
    if (bidNoticeNos == null || bidNoticeNos.isBlank()) {
      return List.of();
    }
    return Arrays.stream(bidNoticeNos.split(","))
        .map(String::strip)
        .filter(no -> !no.isEmpty())
        .toList();
  }

  public Optional<String> pick(String bidNoticeNos, Map<String, LocalDateTime> firstNoticedAt) {
    return candidates(bidNoticeNos).stream()
        .filter(firstNoticedAt::containsKey)
        .min(Comparator.comparing((String no) -> firstNoticedAt.get(no)).thenComparing(no -> no));
  }
}
