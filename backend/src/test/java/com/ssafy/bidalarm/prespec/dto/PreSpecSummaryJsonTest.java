package com.ssafy.bidalarm.prespec.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** FR-MATCH-02.4 사전규격 검색·찜 등이 쓰는 PreSpecSummary는 matchedKeywords가 없다 */
class PreSpecSummaryJsonTest {

  @Test
  @DisplayName("6. PreSpecSummary JSON에는 matchedKeywords 키가 없다")
  void PreSpecSummary_JSON에_matchedKeywords가_없다() {
    PreSpecSummary summary =
        new PreSpecSummary(
            "A",
            "제목",
            "기관",
            1000L,
            LocalDateTime.of(2026, 12, 10, 18, 0),
            LocalDateTime.of(2026, 12, 1, 9, 30),
            null,
            false);

    JsonNode json = new ObjectMapper().findAndRegisterModules().valueToTree(summary);

    assertThat(json.has("matchedKeywords")).isFalse();
    assertThat(json.has("watched")).isTrue();
  }
}
