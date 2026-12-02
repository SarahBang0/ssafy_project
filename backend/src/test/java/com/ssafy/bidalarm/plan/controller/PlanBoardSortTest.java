package com.ssafy.bidalarm.plan.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.ssafy.bidalarm.watch.controller.WatchApiTestBase;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-PLAN-01.2 보드 {@code closed}·{@code canceled} 계산과 칸 안 정렬 (케이스 1~6). 케이스 7(01.1 임시 기대 바꿈)은
 * {@link PlanBoardTest}의 [2]·[9]에 있다.
 *
 * <p>시계는 UTC 영역의 {@code 2026-12-03T01:00:00Z}, 곧 KST 2026-12-03 10:00:00이다. 정렬은 마감 전(마감 오름차순) → 마감
 * 지난(최근 마감 먼저) → 마감 없음, 같은 마감은 watch.id 내림차순이고 단계(stage)로 나누지 않는다.
 */
class PlanBoardSortTest extends WatchApiTestBase {

  /** 테스트 시계의 KST 현재 시각. */
  private static final LocalDateTime NOW_KST = LocalDateTime.of(2026, 12, 3, 10, 0, 0);

  private static final DateTimeFormatter SQL_TIME =
      DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

  /** 지금(KST 10:00:00)에서 일수·초만큼 떨어진 마감 문자열. */
  private static String closeAt(long days, long seconds) {
    return NOW_KST.plusDays(days).plusSeconds(seconds).format(SQL_TIME);
  }

  private static String closeAtDays(long days) {
    return closeAt(days, 0);
  }

  private ResultActions getPlans() throws Exception {
    return mockMvc.perform(get("/api/plans").header("Authorization", 김철수()));
  }

  private JsonNode items(ResultActions result) throws Exception {
    return objectMapper
        .readTree(result.andReturn().getResponse().getContentAsString())
        .path("data")
        .path("items");
  }

  /** items의 watchId를 나온 순서대로 돌려준다. stage가 null이 아니면 그 단계만 거른다. */
  private List<Long> itemWatchIds(ResultActions result, String stage) throws Exception {
    List<Long> ids = new ArrayList<>();
    items(result)
        .forEach(
            item -> {
              if (stage == null || stage.equals(item.path("stage").asText())) {
                ids.add(item.path("watchId").asLong());
              }
            });
    return ids;
  }

  private static String itemOf(long watchId) {
    return "$.data.items[?(@.watchId == %d)]".formatted(watchId);
  }

  // 1
  @Test
  @DisplayName(
      "[1] 마감이 09:59:59·10:00:00(정각)·10:00:01·없음이면 closed는 true·false·false·false이고 정각부터 순서대로 나온다 (UTC 시계도 KST로 비교)")
  void 마감_정각은_마감_전이고_경계_앞뒤와_없음을_가른다() throws Exception {
    // Given 마감 KST 09:59:59 / 10:00:00(정각) / 10:00:01 / 없음 (시계는 UTC 영역)
    long before = insertSortBidWatch(1, closeAt(0, -1));
    long exact = insertSortBidWatch(2, closeAt(0, 0));
    long after = insertSortBidWatch(3, closeAt(0, 1));
    long none = insertSortBidWatch(4, null);

    // When
    ResultActions result = getPlans();

    // Then 1초 전만 마감 지남(true), 정각·1초 뒤·마감 없음은 false
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.items", hasSize(4)));
    result
        .andExpect(jsonPath(itemOf(before) + ".closed", contains(true)))
        .andExpect(jsonPath(itemOf(exact) + ".closed", contains(false)))
        .andExpect(jsonPath(itemOf(after) + ".closed", contains(false)))
        .andExpect(jsonPath(itemOf(none) + ".closed", contains(false)));
    // And 정각 → 1초 뒤 → 1초 전(지난 것) → 마감 없음
    assertThat(itemWatchIds(result, null)).containsExactly(exact, after, before, none);
  }

  // 2
  @Test
  @DisplayName("[2] 최신 차수가 CANCELED인 공고 찜은 canceled true, 일반 공고 찜은 false다")
  void 최신_차수가_취소면_canceled가_true다() throws Exception {
    // Given 취소 공고(차수 000 ACTIVE, 001 CANCELED) 찜과 일반 공고 찜 (둘 다 마감 전)
    long canceled = insertBidWatch(COMPANY_A, CANCELED, KIM);
    long normal = insertSortBidWatch(1, closeAtDays(5));

    // When
    ResultActions result = getPlans();

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.items", hasSize(2)));
    result
        .andExpect(jsonPath(itemOf(canceled) + ".canceled", contains(true)))
        .andExpect(jsonPath(itemOf(normal) + ".canceled", contains(false)));
  }

  // 3
  @Test
  @DisplayName("[3] 취소이면서 마감 지난 공고 찜은 canceled true이고 closed도 true다 (취소여도 closed는 마감으로)")
  void 취소이면서_마감_지난_공고는_closed도_true다() throws Exception {
    // Given 차수 000이 CANCELED인 공고, 마감은 3일 전
    insertSortBid(1, "CANCELED", closeAtDays(-3));
    long watchId = insertBidWatch(COMPANY_A, sortBidNo(1), KIM);

    // When
    ResultActions result = getPlans();

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath(itemOf(watchId) + ".canceled", contains(true)))
        .andExpect(jsonPath(itemOf(watchId) + ".closed", contains(true)));
  }

  // 4
  @Test
  @DisplayName("[4] 마감 +2일·+1일·−1일·−3일·없음을 섞어 넣어도 +1일 → +2일 → −1일 → −3일 → 없음 순이다")
  void 마감_전은_가까운_순_지난_것은_최근_순_마감_없음은_맨_뒤다() throws Exception {
    // Given 찜을 섞인 순서로 넣는다
    long past1 = insertSortBidWatch(1, closeAtDays(-1));
    long future2 = insertSortBidWatch(2, closeAtDays(2));
    long none = insertSortBidWatch(3, null);
    long past3 = insertSortBidWatch(4, closeAtDays(-3));
    long future1 = insertSortBidWatch(5, closeAtDays(1));

    // When
    ResultActions result = getPlans();

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.items", hasSize(5)));
    assertThat(itemWatchIds(result, null)).containsExactly(future1, future2, past1, past3, none);
  }

  // 5
  @Test
  @DisplayName("[5] 같은 마감(마감 전) 3건, 같은 마감(지난 것) 2건, 마감 없음 2건은 그룹 안에서 watch.id 내림차순이다")
  void 같은_마감끼리는_watch_id_내림차순이다() throws Exception {
    // Given 그룹을 섞어 넣는다 (각 그룹 안에서는 id가 넣은 순서대로 커진다)
    String future = closeAtDays(2);
    String past = closeAtDays(-2);
    long future1 = insertSortBidWatch(1, future);
    long past1 = insertSortBidWatch(2, past);
    long none1 = insertSortBidWatch(3, null);
    long future2 = insertSortBidWatch(4, future);
    long past2 = insertSortBidWatch(5, past);
    long none2 = insertSortBidWatch(6, null);
    long future3 = insertSortBidWatch(7, future);

    // When
    ResultActions result = getPlans();

    // Then 마감 전 → 지난 것 → 없음, 각 그룹은 id 내림차순
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.items", hasSize(7)));
    assertThat(itemWatchIds(result, null))
        .containsExactly(future3, future2, future1, past2, past1, none2, none1);
  }

  // 6
  @Test
  @DisplayName("[6] 단계 NOTICE·PREP·BID·RESULT가 섞여도 마감 기준 한 줄 순서이고, 같은 단계끼리 골라도 마감순이다")
  void 단계로_나누지_않고_마감_기준_한_줄이다() throws Exception {
    // Given 단계가 섞인 찜 8장 (마감도 제각각)
    long noticeP3 = insertStageWatch(1, "NOTICE", closeAtDays(3));
    long prepP1 = insertStageWatch(2, "PREP", closeAtDays(1));
    long bidM1 = insertStageWatch(3, "BID", closeAtDays(-1));
    long resultM2 = insertStageWatch(4, "RESULT", closeAtDays(-2));
    long noticeP2 = insertStageWatch(5, "NOTICE", closeAtDays(2));
    long bidNone = insertStageWatch(6, "BID", null);
    long prepM5 = insertStageWatch(7, "PREP", closeAtDays(-5));
    long resultP4 = insertStageWatch(8, "RESULT", closeAtDays(4));

    // When
    ResultActions result = getPlans();

    // Then 단계와 무관하게 마감 전(가까운 순) → 지난 것(최근 순) → 마감 없음
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.items", hasSize(8)));
    assertThat(itemWatchIds(result, null))
        .containsExactly(prepP1, noticeP2, noticeP3, resultP4, bidM1, resultM2, prepM5, bidNone);
    // And 한 단계만 골라도 마감순이 유지된다
    assertThat(itemWatchIds(result, "NOTICE")).containsExactly(noticeP2, noticeP3);
    assertThat(itemWatchIds(result, "PREP")).containsExactly(prepP1, prepM5);
    assertThat(itemWatchIds(result, "BID")).containsExactly(bidM1, bidNone);
    assertThat(itemWatchIds(result, "RESULT")).containsExactly(resultP4, resultM2);
  }

  /** 지정한 단계의 공고 찜을 넣고 watch.id를 돌려준다. */
  private long insertStageWatch(int n, String stage, String closeAt) {
    insertSortBid(n, "ACTIVE", closeAt);
    return insertBidWatch(COMPANY_A, sortBidNo(n), KIM, stage, null, null);
  }
}
