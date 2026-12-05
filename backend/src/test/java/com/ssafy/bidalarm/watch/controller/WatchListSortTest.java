package com.ssafy.bidalarm.watch.controller;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-WATCH-03.3 마감순 정렬. 고정 시계 2026-12-03 10:00 KST에서 마감 전(오름차순) → 마감 지남(최근 마감 먼저) → 마감 없음 순서와
 * 동률·경계를 확인한다 (케이스 1~4. 5~13은 {@link WatchListPageTest}, 14는 {@link WatchListTest}의 [3], 15는 기존
 * 테스트를 그대로 돌려 확인한다). 공고 번호는 {@code sortBidNo(n)}이고, 항목은 번호 n의 순서로 비교한다. watch.id 순서가 우연히 정답과 같지 않게
 * 넣는 순서를 정한다.
 */
class WatchListSortTest extends WatchApiTestBase {

  private static String[] bidNos(int... ns) {
    String[] result = new String[ns.length];
    for (int i = 0; i < ns.length; i++) {
      result[i] = sortBidNo(ns[i]);
    }
    return result;
  }

  // 1
  @Test
  @DisplayName("[1] 마감 12/03 10:00·12/03 17:00·12/04·12/02·12/01·null 여섯 개는 그 순서 그대로 나온다")
  void 마감_전_오름차순_뒤에_지난_것_최근순_맨_뒤에_마감_없음이_나온다() throws Exception {
    // Given 넣는 순서(= watch.id 순서)는 정답과 다르게: 12/01(1) null(2) 12/04(3) 10:00(4) 12/02(5) 17:00(6)
    insertSortBidWatch(1, "2026-12-01 10:00:00");
    insertSortBidWatch(2, null);
    insertSortBidWatch(3, "2026-12-04 10:00:00");
    insertSortBidWatch(4, "2026-12-03 10:00:00");
    insertSortBidWatch(5, "2026-12-02 10:00:00");
    insertSortBidWatch(6, "2026-12-03 17:00:00");

    // When
    ResultActions result = getWatches(김철수());

    // Then 마감 전(10:00 → 17:00 → 12/04), 마감 지남(12/02 → 12/01), 마감 없음
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.totalCount").value(6))
        .andExpect(jsonPath("$.data.items[*].bid.bidNoticeNo", contains(bidNos(4, 6, 3, 5, 1, 2))));
  }

  // 2
  @Test
  @DisplayName("[2] 마감 전 구역에서 마감이 같으면 watch.id가 큰(나중에 찜한) 것이 먼저다")
  void 마감_전_같은_마감이면_watch_id_큰_것이_먼저다() throws Exception {
    // Given 12/05가 같은 둘(1·2)을 먼저, 더 늦은 12/06(3)을 마지막에 찜
    insertSortBidWatch(1, "2026-12-05 10:00:00");
    insertSortBidWatch(2, "2026-12-05 10:00:00");
    insertSortBidWatch(3, "2026-12-06 10:00:00");

    // When
    ResultActions result = getWatches(김철수());

    // Then 같은 마감은 id 큰 2가 먼저, 그다음 1, 마감이 늦은 3은 뒤
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items[*].bid.bidNoticeNo", contains(bidNos(2, 1, 3))));
  }

  @Test
  @DisplayName("[2] 마감 지난 구역에서 마감이 같으면 watch.id가 큰 것이 먼저다")
  void 마감_지난_같은_마감이면_watch_id_큰_것이_먼저다() throws Exception {
    // Given 12/02가 같은 둘(1·2)을 먼저, 더 오래된 12/01(3)을 마지막에 찜
    insertSortBidWatch(1, "2026-12-02 10:00:00");
    insertSortBidWatch(2, "2026-12-02 10:00:00");
    insertSortBidWatch(3, "2026-12-01 10:00:00");

    // When
    ResultActions result = getWatches(김철수());

    // Then 12/02끼리는 id 큰 2가 먼저, 그다음 1, 더 오래된 3은 뒤
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items[*].bid.bidNoticeNo", contains(bidNos(2, 1, 3))));
  }

  @Test
  @DisplayName("[2] 마감이 둘 다 null이면 watch.id가 큰 것이 먼저다")
  void 마감이_둘_다_null이면_watch_id_큰_것이_먼저다() throws Exception {
    // Given 마감 있는 1을 먼저, null인 둘(2·3)을 나중에 찜
    insertSortBidWatch(1, "2026-12-06 10:00:00");
    insertSortBidWatch(2, null);
    insertSortBidWatch(3, null);

    // When
    ResultActions result = getWatches(김철수());

    // Then 마감 있는 1이 먼저, null끼리는 id 큰 3이 2보다 먼저
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items[*].bid.bidNoticeNo", contains(bidNos(1, 3, 2))));
  }

  // 3
  @Test
  @DisplayName("[3] 마감 정각(10:00:00)은 마감 전 구역의 맨 앞이다")
  void 마감_정각은_마감_전_구역의_맨_앞이다() throws Exception {
    // Given 정각(1), 1초 뒤(2), 1초 앞(3)을 이 순서로 찜
    insertSortBidWatch(1, "2026-12-03 10:00:00");
    insertSortBidWatch(2, "2026-12-03 10:00:01");
    insertSortBidWatch(3, "2026-12-03 09:59:59");

    // When
    ResultActions result = getWatches(김철수());

    // Then 정각 → 1초 뒤 → (마감 지남) 1초 앞
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items[0].closed").value(false))
        .andExpect(jsonPath("$.data.items[*].bid.bidNoticeNo", contains(bidNos(1, 2, 3))));
  }

  @Test
  @DisplayName("[3] 마감 1초 지난(09:59:59) 것은 마감 지난 구역의 맨 앞이다")
  void 마감_1초_지난_것은_마감_지난_구역의_맨_앞이다() throws Exception {
    // Given 1초 지남(1), 하루 전(2), 마감 전(3)을 이 순서로 찜
    insertSortBidWatch(1, "2026-12-03 09:59:59");
    insertSortBidWatch(2, "2026-12-02 10:00:00");
    insertSortBidWatch(3, "2026-12-04 10:00:00");

    // When
    ResultActions result = getWatches(김철수());

    // Then 마감 전 3, 그 뒤 마감 지난 구역에서 09:59:59가 맨 앞
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(3)))
        .andExpect(jsonPath("$.data.items[1].closed").value(true))
        .andExpect(jsonPath("$.data.items[*].bid.bidNoticeNo", contains(bidNos(3, 1, 2))));
  }

  // 4
  @Test
  @DisplayName("[4] 포기한 찜과 취소된 공고 찜도 특별 취급 없이 마감 시각으로만 정렬된다")
  void 포기한_찜과_취소된_찜도_마감만_본다() throws Exception {
    // Given 정상 12/06(1), 포기한 찜 12/05(2), 취소 공고 12/04(3), 마감 지난 취소 공고 12/02(4)
    insertSortBid(1, "ACTIVE", "2026-12-06 10:00:00");
    insertBidWatch(COMPANY_A, sortBidNo(1), KIM);
    insertSortBid(2, "ACTIVE", "2026-12-05 10:00:00");
    insertBidWatch(COMPANY_A, sortBidNo(2), KIM, "NOTICE", "2026-12-01 14:30:00", null);
    insertSortBid(3, "CANCELED", "2026-12-04 10:00:00");
    insertBidWatch(COMPANY_A, sortBidNo(3), KIM);
    insertSortBid(4, "CANCELED", "2026-12-02 10:00:00");
    insertBidWatch(COMPANY_A, sortBidNo(4), KIM);

    // When
    ResultActions result = getWatches(김철수());

    // Then 마감 전 3 → 2 → 1, 마감 지난 4
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.totalCount").value(4))
        .andExpect(jsonPath("$.data.items[*].bid.bidNoticeNo", contains(bidNos(3, 2, 1, 4))));
  }
}
