package com.ssafy.bidalarm.watch.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-DATA-10.4 케이스 1~4. 찜 목록에서 공고·사전규격 두 칸이 모두 채워진 행(연결 행)은 공고 카드 한 장으로만 나온다. 고정 시계 2026-12-03
 * 10:00 KST. 공고는 {@code sortBidNo(n)}, 사전규격은 {@code listPreSpecNo(n)}이다.
 */
class WatchListLinkedCardTest extends WatchApiTestBase {

  /** 공고 n(마감 bidClose)과 사전규격 n(의견 마감 specClose)을 넣고, 두 칸이 다 채워진 찜 행의 watch.id를 돌려준다. */
  private long insertLinkedWatch(int n, String bidClose, String specClose) {
    insertSortBid(n, "ACTIVE", bidClose);
    insertPreSpec(listPreSpecNo(n), specClose, sortBidNo(n));
    jdbc.update(
        "INSERT INTO watch (company_id, bid_no, pre_spec_no, status, created_by, updated_by,"
            + " created_at, updated_at) VALUES (?, ?, ?, 'NOTICE', ?, ?, '2026-11-30 09:00:00',"
            + " '2026-11-30 09:00:00')",
        COMPANY_A,
        sortBidNo(n),
        listPreSpecNo(n),
        KIM,
        KIM);
    return jdbc.queryForObject(
        "SELECT id FROM watch WHERE company_id = ? AND bid_no = ?",
        Long.class,
        COMPANY_A,
        sortBidNo(n));
  }

  /** 연결 2(1·2) + 공고만 1(3) + 사전규격만 1(4)을 넣는다. watch.id 순서대로 돌려준다. */
  private long[] seedFour() {
    long linked1 = insertLinkedWatch(1, "2026-12-10 10:00:00", "2026-12-04 10:00:00");
    long linked2 = insertLinkedWatch(2, "2026-12-11 10:00:00", "2026-12-05 10:00:00");
    long bidOnly = insertSortBidWatch(3, "2026-12-12 10:00:00");
    insertPreSpec(listPreSpecNo(4), "2026-12-06 10:00:00", null);
    long specOnly = insertPreSpecWatch(COMPANY_A, listPreSpecNo(4), KIM);
    return new long[] {linked1, linked2, bidOnly, specOnly};
  }

  private JsonNode items(ResultActions result) throws Exception {
    return objectMapper
        .readTree(result.andReturn().getResponse().getContentAsString())
        .path("data")
        .path("items");
  }

  /** "targetType:번호" 꼴로 나온 순서대로 돌려준다 (BID는 공고번호, PRE_SPEC은 사전규격번호). */
  private List<String> cards(ResultActions result) throws Exception {
    List<String> cards = new ArrayList<>();
    items(result)
        .forEach(
            item ->
                cards.add(
                    "BID".equals(item.path("targetType").asText())
                        ? "BID:" + item.path("bid").path("bidNoticeNo").asText()
                        : "PRE_SPEC:" + item.path("preSpec").path("preSpecNo").asText()));
    return cards;
  }

  // 1
  @Test
  @DisplayName("[1] 연결 행 2 + 공고만 1 + 사전규격만 1이면 totalCount 4이고 연결 행은 공고 카드로 한 번씩만 나온다")
  void 연결된_찜은_공고_카드_한_장으로만_나온다() throws Exception {
    // Given
    seedFour();

    // When
    ResultActions result = getWatchesWithQuery(김철수(), "size", "20");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.totalCount").value(4))
        .andExpect(jsonPath("$.data.items", hasSize(4)));
    assertThat(cards(result))
        .containsExactlyInAnyOrder(
            "BID:" + sortBidNo(1),
            "BID:" + sortBidNo(2),
            "BID:" + sortBidNo(3),
            "PRE_SPEC:" + listPreSpecNo(4));
  }

  // 2
  @Test
  @DisplayName("[2] 같은 데이터를 size=2로 나누면 첫 쪽 2건·둘째 쪽 2건이고 겹치거나 빠진 카드가 없다")
  void 연결된_찜이_있어도_쪽을_나누면_겹치거나_빠지지_않는다() throws Exception {
    // Given
    long[] watchIds = seedFour();

    // When
    ResultActions page1 = getWatchesWithQuery(김철수(), "page", "1", "size", "2");
    ResultActions page2 = getWatchesWithQuery(김철수(), "page", "2", "size", "2");

    // Then
    page1
        .andExpect(jsonPath("$.data.totalCount").value(4))
        .andExpect(jsonPath("$.data.items", hasSize(2)));
    page2
        .andExpect(jsonPath("$.data.totalCount").value(4))
        .andExpect(jsonPath("$.data.items", hasSize(2)));
    List<Long> ids = new ArrayList<>();
    items(page1).forEach(item -> ids.add(item.path("watchId").asLong()));
    items(page2).forEach(item -> ids.add(item.path("watchId").asLong()));
    assertThat(ids).containsExactlyInAnyOrder(watchIds[0], watchIds[1], watchIds[2], watchIds[3]);
  }

  // 3
  @Test
  @DisplayName("[3] 연결 행의 공고 마감이 사전규격 의견 마감보다 늦으면 정렬은 공고 마감 기준이다")
  void 연결된_찜은_공고_마감으로_정렬된다() throws Exception {
    // Given 연결 행: 공고 마감 12/20, 의견 마감 12/05. 공고만: 마감 12/10
    // 연결 행은 '준비'(PREP)로 옮겨 맨 앞(FR-DATA-10.5) 조건 밖에서 마감 기준만 본다
    long linked = insertLinkedWatch(1, "2026-12-20 10:00:00", "2026-12-05 10:00:00");
    jdbc.update("UPDATE watch SET status = 'PREP' WHERE id = ?", linked);
    insertSortBidWatch(2, "2026-12-10 10:00:00");

    // When
    ResultActions result = getWatchesWithQuery(김철수(), "size", "20");

    // Then 공고 마감 12/10 → 12/20 순서, 연결 행은 한 번만
    assertThat(cards(result)).containsExactly("BID:" + sortBidNo(2), "BID:" + sortBidNo(1));
  }

  // 4
  @Test
  @DisplayName("[4] 연결 행인데 bid_notice 행이 없으면 목록·건수에서 빠지고 사전규격 카드로도 나오지 않는다")
  void 공고_행이_없는_연결_찜은_어느_카드로도_나오지_않는다() throws Exception {
    // Given bid 행만 있고 bid_notice가 없는 공고와 사전규격이 연결된 찜 + 정상 공고 찜 하나
    insertBidWithoutNotice();
    insertPreSpec(listPreSpecNo(1), "2026-12-05 10:00:00", NO_NOTICE);
    jdbc.update(
        "INSERT INTO watch (company_id, bid_no, pre_spec_no, status, created_by, updated_by,"
            + " created_at, updated_at) VALUES (?, ?, ?, 'NOTICE', ?, ?, '2026-11-30 09:00:00',"
            + " '2026-11-30 09:00:00')",
        COMPANY_A,
        NO_NOTICE,
        listPreSpecNo(1),
        KIM,
        KIM);
    insertSortBidWatch(2, "2026-12-10 10:00:00");

    // When
    ResultActions result = getWatchesWithQuery(김철수(), "size", "20");

    // Then
    result.andExpect(jsonPath("$.data.totalCount").value(1));
    assertThat(cards(result)).containsExactly("BID:" + sortBidNo(2));
  }
}
