package com.ssafy.bidalarm.watch.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasKey;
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
 * FR-DATA-10.5 케이스 1~5. 연결 행(공고·사전규격 두 칸이 모두 채워진 찜)은 {@code fromPreSpec}이 true이고, 사전규격 단계(NOTICE)에서
 * 포기하지 않았고 마감이 지나지 않은 연결 행은 목록 맨 앞에 나온다. 시계는 테스트 공통 바탕의 고정 시각(2026-12-03 10:00 KST)이다. 공고는 {@code
 * sortBidNo(n)}, 사전규격은 {@code listPreSpecNo(n)}이다.
 */
class WatchListFromPreSpecTest extends WatchApiTestBase {

  /** 공고 n(상태 bidStatus, 마감 bidClose)과 사전규격 n을 넣고 두 칸이 채워진 찜 행(단계 stage)의 watch.id를 돌려준다. */
  private long insertLinkedWatch(int n, String bidStatus, String bidClose, String stage) {
    insertSortBid(n, bidStatus, bidClose);
    insertPreSpec(listPreSpecNo(n), "2026-12-05 10:00:00", sortBidNo(n));
    jdbc.update(
        "INSERT INTO watch (company_id, bid_no, pre_spec_no, status, created_by, updated_by,"
            + " created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, '2026-11-30 09:00:00',"
            + " '2026-11-30 09:00:00')",
        COMPANY_A,
        sortBidNo(n),
        listPreSpecNo(n),
        stage,
        KIM,
        KIM);
    return jdbc.queryForObject(
        "SELECT id FROM watch WHERE company_id = ? AND bid_no = ?",
        Long.class,
        COMPANY_A,
        sortBidNo(n));
  }

  /** 맨 앞 후보 연결 행: ACTIVE 공고, NOTICE 단계, 포기 안 함. */
  private long insertFrontCandidate(int n, String bidClose) {
    return insertLinkedWatch(n, "ACTIVE", bidClose, "NOTICE");
  }

  /** 수용 기준 2의 데이터: 맨 앞 후보 5·9(마감 12/20)와 마감이 더 이른 공고 카드 1(12/08). */
  private void seedFrontAndPlain() {
    insertFrontCandidate(5, "2026-12-20 10:00:00");
    insertFrontCandidate(9, "2026-12-20 10:00:00");
    insertSortBidWatch(1, "2026-12-08 10:00:00");
  }

  private JsonNode itemsWith(ResultActions result) throws Exception {
    return objectMapper
        .readTree(result.andReturn().getResponse().getContentAsString())
        .path("data")
        .path("items");
  }

  private List<String> bidNosOf(ResultActions result) throws Exception {
    List<String> nos = new ArrayList<>();
    itemsWith(result).forEach(item -> nos.add(item.path("bid").path("bidNoticeNo").asText()));
    return nos;
  }

  private JsonNode itemOf(ResultActions result, int n) throws Exception {
    for (JsonNode item : itemsWith(result)) {
      if (sortBidNo(n).equals(item.path("bid").path("bidNoticeNo").asText())) {
        return item;
      }
    }
    throw new AssertionError("목록에 공고 " + sortBidNo(n) + " 카드가 없다");
  }

  // 1
  @Test
  @DisplayName("[1] 연결 행의 fromPreSpec은 true이고 공고만 찜한 행은 false다")
  void 연결_행만_fromPreSpec이_true다() throws Exception {
    // Given
    insertFrontCandidate(1, "2026-12-20 10:00:00");
    insertSortBidWatch(2, "2026-12-10 10:00:00");

    // When
    ResultActions result = getWatchesWithQuery(김철수(), "size", "20");

    // Then
    result.andExpect(status().isOk());
    assertThat(itemOf(result, 1).path("fromPreSpec").asBoolean(false)).isTrue();
    assertThat(itemOf(result, 2).path("fromPreSpec").asBoolean(true)).isFalse();
  }

  // 2
  @Test
  @DisplayName("[2] 맨 앞 후보 둘(id 5·9)은 마감이 더 이른 공고 카드보다 앞에 나오고 watch.id 내림차순이다")
  void 맨_앞_후보는_마감이_더_이른_공고_카드보다_앞에_나온다() throws Exception {
    // Given
    seedFrontAndPlain();

    // When
    ResultActions result = getWatchesWithQuery(김철수(), "size", "20");

    // Then 9, 5, 그다음 공고 카드
    assertThat(bidNosOf(result)).containsExactly(sortBidNo(9), sortBidNo(5), sortBidNo(1));
  }

  // 3-a
  @Test
  @DisplayName("[3] 연결 행이 PREP 단계로 옮겨졌으면 맨 앞이 아니라 일반 마감순이고 fromPreSpec은 true다")
  void PREP로_옮긴_연결_행은_맨_앞이_아니다() throws Exception {
    // Given 연결 행 마감 12/20, 일반 공고 마감 12/10
    insertLinkedWatch(1, "ACTIVE", "2026-12-20 10:00:00", "PREP");
    insertSortBidWatch(2, "2026-12-10 10:00:00");

    // When
    ResultActions result = getWatchesWithQuery(김철수(), "size", "20");

    // Then
    assertThat(bidNosOf(result)).containsExactly(sortBidNo(2), sortBidNo(1));
    assertThat(itemOf(result, 1).path("fromPreSpec").asBoolean(false)).isTrue();
  }

  // 3-b
  @Test
  @DisplayName("[3] 연결 행을 포기했으면 맨 앞이 아니라 일반 마감순이고 fromPreSpec은 true다")
  void 포기한_연결_행은_맨_앞이_아니다() throws Exception {
    // Given
    long linked = insertFrontCandidate(1, "2026-12-20 10:00:00");
    jdbc.update("UPDATE watch SET gave_up_at = '2026-12-02 09:00:00' WHERE id = ?", linked);
    insertSortBidWatch(2, "2026-12-10 10:00:00");

    // When
    ResultActions result = getWatchesWithQuery(김철수(), "size", "20");

    // Then
    assertThat(bidNosOf(result)).containsExactly(sortBidNo(2), sortBidNo(1));
    assertThat(itemOf(result, 1).path("fromPreSpec").asBoolean(false)).isTrue();
  }

  // 3-c
  @Test
  @DisplayName("[3] 연결 행의 공고 마감이 지났으면 맨 앞이 아니라 일반 마감순이고 fromPreSpec은 true다")
  void 마감이_지난_연결_행은_맨_앞이_아니다() throws Exception {
    // Given 시계 12/03 10:00 기준 12/02는 지남
    insertFrontCandidate(1, "2026-12-02 10:00:00");
    insertSortBidWatch(2, "2026-12-10 10:00:00");

    // When
    ResultActions result = getWatchesWithQuery(김철수(), "size", "20");

    // Then
    assertThat(bidNosOf(result)).containsExactly(sortBidNo(2), sortBidNo(1));
    assertThat(itemOf(result, 1).path("fromPreSpec").asBoolean(false)).isTrue();
  }

  // 3-d
  @Test
  @DisplayName("[3] 연결 행의 공고 마감이 없으면 맨 앞이 아니라 일반 마감순이고 fromPreSpec은 true다")
  void 마감이_없는_연결_행은_맨_앞이_아니다() throws Exception {
    // Given
    insertFrontCandidate(1, null);
    insertSortBidWatch(2, "2026-12-10 10:00:00");

    // When
    ResultActions result = getWatchesWithQuery(김철수(), "size", "20");

    // Then
    assertThat(bidNosOf(result)).containsExactly(sortBidNo(2), sortBidNo(1));
    assertThat(itemOf(result, 1).path("fromPreSpec").asBoolean(false)).isTrue();
  }

  // 3-e
  @Test
  @DisplayName("[3] 연결 행의 공고가 취소됐으면 맨 앞이 아니라 일반 마감순이고 fromPreSpec은 true다")
  void 취소된_공고의_연결_행은_맨_앞이_아니다() throws Exception {
    // Given
    insertLinkedWatch(1, "CANCELED", "2026-12-20 10:00:00", "NOTICE");
    insertSortBidWatch(2, "2026-12-10 10:00:00");

    // When
    ResultActions result = getWatchesWithQuery(김철수(), "size", "20");

    // Then
    assertThat(bidNosOf(result)).containsExactly(sortBidNo(2), sortBidNo(1));
    assertThat(itemOf(result, 1).path("fromPreSpec").asBoolean(false)).isTrue();
  }

  // 4
  @Test
  @DisplayName("[4] 케이스 2 데이터를 size=2로 나누면 첫 쪽은 9·5, 둘째 쪽은 공고 카드이고 totalCount는 3이다")
  void 맨_앞_후보가_쪽_경계에서도_앞에_나온다() throws Exception {
    // Given
    seedFrontAndPlain();

    // When
    ResultActions page1 = getWatchesWithQuery(김철수(), "page", "1", "size", "2");
    ResultActions page2 = getWatchesWithQuery(김철수(), "page", "2", "size", "2");

    // Then
    page1
        .andExpect(jsonPath("$.data.totalCount").value(3))
        .andExpect(jsonPath("$.data.items", hasSize(2)));
    page2
        .andExpect(jsonPath("$.data.totalCount").value(3))
        .andExpect(jsonPath("$.data.items", hasSize(1)));
    assertThat(bidNosOf(page1)).containsExactly(sortBidNo(9), sortBidNo(5));
    assertThat(bidNosOf(page2)).containsExactly(sortBidNo(1));
  }

  // 5
  @Test
  @DisplayName("[5] GET /api/watches 응답 카드에 fromPreSpec 키가 있다")
  void 목록_응답_카드에_fromPreSpec_키가_있다() throws Exception {
    // Given
    insertSortBidWatch(1, "2026-12-10 10:00:00");

    // When
    ResultActions result = getWatches(김철수());

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0]", hasKey("fromPreSpec")));
  }
}
