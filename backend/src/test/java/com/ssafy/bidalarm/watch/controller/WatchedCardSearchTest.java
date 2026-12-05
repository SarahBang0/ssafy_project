package com.ssafy.bidalarm.watch.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/** FR-WATCH-01.3 검색 카드 {@code watched}. 검색은 공고명 keyword로 이 테스트의 카드만 좁힌다. */
class WatchedCardSearchTest extends WatchedCardTestBase {

  private static final String CLOSE_LATER = "2026-12-20 10:00:00";

  @Test
  @DisplayName("[2] 검색 결과의 찜한 카드만 watched true, totalCount·정렬·collectedAt은 그대로")
  void 검색_결과에도_찜한_카드만_true이고_나머지_응답은_그대로다() throws Exception {
    insertCard(CARD_A, "2026-12-01 08:00:00", CLOSE_LATER);
    insertCard(CARD_B, "2026-12-02 08:00:00", CLOSE_LATER);
    insertBidWatch(COMPANY_A, CARD_A, KIM);
    insertCollectLog();

    ResultActions result =
        searchCards(김철수())
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.totalCount").value(2))
            .andExpect(jsonPath("$.data.page").value(1))
            .andExpect(jsonPath("$.data.size").value(20))
            .andExpect(jsonPath("$.data.collectedAt").value("2099-01-01T09:00:00+09:00"));

    // 최신순(공고 등록 시각 내림차순)이라 B, A
    JsonNode items = body(result).path("data").path("items");
    assertThat(items.get(0).path("bidNoticeNo").asText()).isEqualTo(CARD_B);
    assertThat(items.get(1).path("bidNoticeNo").asText()).isEqualTo(CARD_A);
    assertThat(searchWatched(result)).containsEntry(CARD_A, true).containsEntry(CARD_B, false);
  }

  @Test
  @DisplayName("[5] 헤더 없이 검색하면 모든 카드 watched false, 찜 조회는 0번")
  void 헤더_없으면_검색_카드가_모두_false이고_찜_조회가_없다() throws Exception {
    insertCard(CARD_A, "2026-12-01 08:00:00", CLOSE_LATER);
    insertCard(CARD_B, "2026-12-02 08:00:00", CLOSE_LATER);
    insertBidWatch(COMPANY_A, CARD_A, KIM);

    ResultActions result = searchCards(null).andExpect(status().isOk());

    assertThat(searchWatched(result)).containsEntry(CARD_A, false).containsEntry(CARD_B, false);
    verifyWatchLookupNever();
  }

  @Test
  @DisplayName("[6] 잘못된 토큰이면 검색은 401 (기존 동작 그대로)")
  void 잘못된_토큰이면_검색은_401이다() throws Exception {
    searchCards("Bearer not-a-token").andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("[10] 검색 결과에 카드가 있으면 찜 조회는 한 번, 결과 공고번호를 모두 넘긴다")
  void 검색은_찜을_한_번만_조회한다() throws Exception {
    insertCard(CARD_A, "2026-12-01 08:00:00", CLOSE_LATER);
    insertCard(CARD_B, "2026-12-02 08:00:00", CLOSE_LATER);

    searchCards(김철수()).andExpect(status().isOk());

    Lookup lookup = verifyWatchLookupOnce();
    assertThat(lookup.companyId()).isEqualTo(COMPANY_A);
    assertThat(lookup.bidNos()).containsExactlyInAnyOrder(CARD_A, CARD_B);
  }

  @Test
  @DisplayName("[10] 로그인했어도 검색 결과가 0장이면 찜 조회는 0번")
  void 검색_결과가_없으면_찜_조회가_없다() throws Exception {
    searchCards(김철수())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.totalCount").value(0))
        .andExpect(jsonPath("$.data.items").isEmpty());

    verifyWatchLookupNever();
  }
}
