package com.ssafy.bidalarm.plan.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.watch.controller.WatchApiTestBase;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FR-PLAN-02.4 체크리스트 항목 삭제 {@code DELETE /api/checklist-items/{itemId}}. 삭제·sortOrder 유지(1), 보드 개수
 * 0(2), 404(3), 다른 회사·숫자 아님(4), 포기한 찜(5), 401(6).
 */
class ChecklistDeleteTest extends WatchApiTestBase {

  // ───────── 도우미 ─────────

  @Autowired private AccessTokenProvider tokenProvider;

  private String 박민수토큰() {
    return "Bearer " + tokenProvider.issue(PARK, COMPANY_B, "OWNER").token();
  }

  /** 삭제 DELETE. authorization이 null이면 헤더 없음. */
  private ResultActions deleteItem(String authorization, Object itemId) throws Exception {
    MockHttpServletRequestBuilder request = delete("/api/checklist-items/{itemId}", itemId);
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    return mockMvc.perform(request);
  }

  private ResultActions getPlans(String authorization) throws Exception {
    return mockMvc.perform(get("/api/plans").header("Authorization", authorization));
  }

  /** 항목을 넣고 id를 돌려준다. done이 true면 완료로 만든다. */
  private long insertItem(long watchId, String title, int sortOrder, boolean done) {
    insertChecklistItem(watchId, title, sortOrder);
    long id =
        jdbc.queryForObject(
            "SELECT id FROM plan_checklist_item WHERE watch_id = ? AND title = ? AND sort_order = ?",
            Long.class,
            watchId,
            title,
            sortOrder);
    if (done) {
      jdbc.update("UPDATE plan_checklist_item SET done = TRUE WHERE id = ?", id);
    }
    return id;
  }

  private List<Map<String, Object>> itemRows(long itemId) {
    return jdbc.queryForList("SELECT * FROM plan_checklist_item WHERE id = ?", itemId);
  }

  private List<Map<String, Object>> rowsOf(long watchId) {
    return jdbc.queryForList(
        "SELECT * FROM plan_checklist_item WHERE watch_id = ? ORDER BY id", watchId);
  }

  // 1
  @Test
  @DisplayName("[1] 이영희가 기본 항목과 2번 항목을 차례로 지우면 둘 다 200 data null이고 3번 항목·다른 찜의 항목은 그대로다")
  void 항목을_지우면_그_행만_없어지고_나머지는_그대로다() throws Exception {
    // Given 찜 A에 항목 3개(1번은 기본 항목 「서류 확인」), 같은 회사의 다른 찜 B에 항목 1개
    long watchA = insertBidWatch(COMPANY_A, MAIN, KIM);
    long first = insertItem(watchA, "서류 확인", 1, false);
    long second = insertItem(watchA, "제안서", 2, false);
    long third = insertItem(watchA, "투찰", 3, false);
    long watchB = insertBidWatch(COMPANY_A, CLOSED, KIM);
    insertItem(watchB, "서류 확인", 1, false);
    List<Map<String, Object>> thirdBefore = itemRows(third);
    List<Map<String, Object>> otherBefore = rowsOf(watchB);

    // When 같은 회사 이영희가 1번, 이어서 2번을 삭제
    ResultActions firstResult = deleteItem(이영희(), first);
    ResultActions secondResult = deleteItem(이영희(), second);

    // Then 둘 다 200, data 키가 있고 null
    for (ResultActions result : List.of(firstResult, secondResult)) {
      result
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.success").value(true))
          .andExpect(jsonPath("$", hasKey("data")))
          .andExpect(jsonPath("$.data").value(nullValue()));
    }
    assertThat(itemRows(first)).isEmpty();
    assertThat(itemRows(second)).isEmpty();
    // And 3번 항목은 sort_order 3 그대로이고 다른 찜의 항목도 그대로
    assertThat(itemRows(third)).isEqualTo(thirdBefore);
    assertThat(itemRows(third).get(0).get("SORT_ORDER")).isEqualTo(3);
    assertThat(rowsOf(watchA)).hasSize(1);
    assertThat(rowsOf(watchB)).isEqualTo(otherBefore);
  }

  // 2
  @Test
  @DisplayName("[2] 완료한 항목 하나뿐인 찜에서 그 항목을 지우면 보드 카드의 checklistTotal·checklistDone이 0이다")
  void 마지막_항목을_지우면_보드_개수가_0이다() throws Exception {
    // Given 완료한 항목 1개만 있는 찜
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    long itemId = insertItem(watchId, "서류 확인", 1, true);
    String card = "$.data.items[?(@.watchId == %d)]".formatted(watchId);

    // When 삭제 뒤 보드 조회
    deleteItem(김철수(), itemId).andExpect(status().isOk());
    ResultActions board = getPlans(김철수());

    // Then
    board
        .andExpect(status().isOk())
        .andExpect(jsonPath(card + ".checklistTotal", contains(0)))
        .andExpect(jsonPath(card + ".checklistDone", contains(0)));
  }

  // 3
  @Test
  @DisplayName("[3] 방금 지운 항목을 다시 지우면 404 WATCH_NOT_FOUND다")
  void 이미_지운_항목은_404를_준다() throws Exception {
    // Given 한 번 지운 항목
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    long itemId = insertItem(watchId, "서류 확인", 1, false);
    deleteItem(김철수(), itemId).andExpect(status().isOk());

    // When
    ResultActions result = deleteItem(김철수(), itemId);

    // Then
    result
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("WATCH_NOT_FOUND"));
  }

  // 3
  @Test
  @DisplayName("[3] 처음부터 없는 itemId는 404 WATCH_NOT_FOUND다")
  void 없는_itemId는_404를_준다() throws Exception {
    // Given 어떤 항목도 없는 id

    // When
    ResultActions result = deleteItem(김철수(), 99999999L);

    // Then
    result
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("WATCH_NOT_FOUND"));
  }

  // 4
  @Test
  @DisplayName("[4] 다른 회사 찜의 항목은 404 WATCH_NOT_FOUND이고 행이 그대로다")
  void 다른_회사_항목은_404를_주고_지워지지_않는다() throws Exception {
    // Given 회사 9001의 찜에 달린 항목
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    long itemId = insertItem(watchId, "서류 확인", 1, false);
    List<Map<String, Object>> before = itemRows(itemId);

    // When 회사 9002 박민수가 삭제
    ResultActions result = deleteItem(박민수토큰(), itemId);

    // Then
    result
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("WATCH_NOT_FOUND"));
    assertThat(itemRows(itemId)).isEqualTo(before);
  }

  // 4
  @Test
  @DisplayName("[4] itemId가 숫자가 아니면 400 INVALID_INPUT이다")
  void itemId가_숫자가_아니면_400을_준다() throws Exception {
    // Given 숫자가 아닌 경로 값 abc

    // When
    ResultActions result = deleteItem(김철수(), "abc");

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 5
  @Test
  @DisplayName("[5] 포기한 찜의 항목도 200이고 행이 없어진다")
  void 포기한_찜의_항목도_지워진다() throws Exception {
    // Given 포기한 찜(gave_up_at 있음)의 항목
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM, "NOTICE", "2026-11-30 12:00:00", null);
    long itemId = insertItem(watchId, "서류 확인", 1, false);

    // When
    ResultActions result = deleteItem(김철수(), itemId);

    // Then
    result.andExpect(status().isOk());
    assertThat(itemRows(itemId)).isEmpty();
  }

  // 6
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[6] 헤더가 없거나 토큰이 잘못되면 401이고 행이 그대로다")
  @NullSource
  @ValueSource(strings = {"Bearer not-a-valid-token"})
  void 인증이_없거나_잘못되면_401을_준다(String authorization) throws Exception {
    // Given 항목 하나
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    long itemId = insertItem(watchId, "서류 확인", 1, false);
    List<Map<String, Object>> before = itemRows(itemId);

    // When
    ResultActions result = deleteItem(authorization, itemId);

    // Then
    result.andExpect(status().isUnauthorized());
    assertThat(itemRows(itemId)).isEqualTo(before);
  }
}
