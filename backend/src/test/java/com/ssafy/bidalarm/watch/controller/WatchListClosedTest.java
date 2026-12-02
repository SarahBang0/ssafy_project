package com.ssafy.bidalarm.watch.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-WATCH-03.2 마감 지남·취소됨 계산. 고정 시계 2026-12-03 10:00 KST (UTC 영역 시계)에서 {@code closed}·{@code
 * canceled}를 확인한다 (케이스 1~9. 10은 {@link WatchListTest}의 [10], 11은 기존 테스트를 그대로 돌려 확인한다).
 */
class WatchListClosedTest extends WatchApiTestBase {

  private ResultActions listWithExtraWatched(String ord, String status, String closeAt)
      throws Exception {
    insertExtraBid(ord, status, closeAt);
    insertBidWatch(COMPANY_A, EXTRA, KIM);
    return getWatches(김철수());
  }

  // 1
  @Test
  @DisplayName("[1] 마감 정각(closeAt = now)이면 closed는 false다")
  void 마감_정각이면_closed는_false다() throws Exception {
    // Given closeAt 12-03 10:00:00 (KST now와 같음)
    // When
    ResultActions result = listWithExtraWatched("000", "ACTIVE", "2026-12-03 10:00:00");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.items[0].closeAt").value("2026-12-03T10:00:00+09:00"))
        .andExpect(jsonPath("$.data.items[0].closed").value(false));
  }

  // 2
  @Test
  @DisplayName("[2] 마감 1초 지나면(closeAt = 09:59:59) closed는 true다")
  void 마감_1초_지나면_closed는_true다() throws Exception {
    // Given closeAt 12-03 09:59:59
    // When
    ResultActions result = listWithExtraWatched("000", "ACTIVE", "2026-12-03 09:59:59");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.items[0].closed").value(true));
  }

  // 3
  @Test
  @DisplayName("[3] 마감 1초 전이면(closeAt = 10:00:01) closed는 false다")
  void 마감_1초_전이면_closed는_false다() throws Exception {
    // Given closeAt 12-03 10:00:01
    // When
    ResultActions result = listWithExtraWatched("000", "ACTIVE", "2026-12-03 10:00:01");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.items[0].closed").value(false));
  }

  // 4
  @Test
  @DisplayName("[4] closeAt이 null이면 closed는 false이고 항목 closeAt도 null이다")
  void 마감이_없으면_closed는_false이고_closeAt은_null이다() throws Exception {
    // Given 마감 시각이 없는 공고
    // When
    ResultActions result = listWithExtraWatched("000", "ACTIVE", null);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.items[0]", hasKey("closeAt")))
        .andExpect(jsonPath("$.data.items[0].closeAt").value(nullValue()))
        .andExpect(jsonPath("$.data.items[0].closed").value(false));
  }

  // 5
  @Test
  @DisplayName("[5] 최신 차수가 CANCELED이면 canceled는 true다")
  void 최신_차수가_취소면_canceled는_true다() throws Exception {
    // Given CANCELED 공고 (000 ACTIVE → 001 CANCELED)
    insertBidWatch(COMPANY_A, CANCELED, KIM);

    // When
    ResultActions result = getWatches(김철수());

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.items[0].canceled").value(true));
  }

  // 6
  @Test
  @DisplayName("[6] 이전 차수가 CANCELED여도 최신 차수가 ACTIVE이면 canceled는 false다")
  void 이전_차수만_취소면_canceled는_false다() throws Exception {
    // Given 000 CANCELED → 001 ACTIVE
    insertExtraBid("000", "CANCELED", "2026-12-20 10:00:00");
    insertExtraBid("001", "ACTIVE", "2026-12-21 10:00:00");
    insertBidWatch(COMPANY_A, EXTRA, KIM);

    // When
    ResultActions result = getWatches(김철수());

    // Then 최신 차수 001 기준
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.items[0].bid.bidNoticeOrd").value("001"))
        .andExpect(jsonPath("$.data.items[0].canceled").value(false));
  }

  // 7
  @Test
  @DisplayName("[7] 취소 + 마감 지남이면 canceled·closed 둘 다 true다")
  void 취소이고_마감_지났으면_둘_다_true다() throws Exception {
    // Given 최신 차수가 CANCELED이고 마감이 지난 공고
    // When
    ResultActions result = listWithExtraWatched("000", "CANCELED", "2026-12-02 10:00:00");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.items[0].canceled").value(true))
        .andExpect(jsonPath("$.data.items[0].closed").value(true));
  }

  @Test
  @DisplayName("[7] 취소 + 마감 전이면 canceled는 true, closed는 false다")
  void 취소이고_마감_전이면_canceled만_true다() throws Exception {
    // Given 최신 차수가 CANCELED이고 마감이 아직 안 지난 공고
    // When
    ResultActions result = listWithExtraWatched("000", "CANCELED", "2026-12-04 10:00:00");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.items[0].canceled").value(true))
        .andExpect(jsonPath("$.data.items[0].closed").value(false));
  }

  // 8
  @Test
  @DisplayName("[8] 포기한 찜도 같은 규칙으로 계산하고 gaveUpAt은 그대로다")
  void 포기한_찜도_같은_규칙으로_계산한다() throws Exception {
    // Given 마감 지남 + 취소 공고를 포기한 찜
    insertExtraBid("000", "CANCELED", "2026-12-02 10:00:00");
    insertBidWatch(COMPANY_A, EXTRA, KIM, "NOTICE", "2026-12-01 14:30:00", null);

    // When
    ResultActions result = getWatches(김철수());

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.items[0].gaveUpAt").value("2026-12-01T14:30:00+09:00"))
        .andExpect(jsonPath("$.data.items[0].closed").value(true))
        .andExpect(jsonPath("$.data.items[0].canceled").value(true));
  }

  // 9
  @Test
  @DisplayName("[9] 찜 3개 목록을 한 번 부르면 서비스가 Clock을 읽는 호출은 1번이다")
  void 찜_세_개_목록_한_번에_Clock을_한_번만_읽는다() throws Exception {
    // Given 찜 3개, 토큰 발급은 카운트에 들지 않는다
    insertBidWatch(COMPANY_A, MAIN, KIM);
    insertBidWatch(COMPANY_A, CLOSED, KIM);
    insertBidWatch(COMPANY_A, CANCELED, KIM);
    String authorization = 김철수();
    clock.reset();

    // When
    ResultActions result = getWatches(authorization);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.items", hasSize(3)));
    assertThat(clock.watchReads()).isEqualTo(1);
  }
}
