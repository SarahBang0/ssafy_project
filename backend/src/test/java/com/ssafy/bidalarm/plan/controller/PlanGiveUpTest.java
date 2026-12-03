package com.ssafy.bidalarm.plan.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.ssafy.bidalarm.watch.controller.WatchApiTestBase;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FR-PLAN-01.5 포기·되돌리기 {@code POST·DELETE /api/plans/{watchId}/give-up}. 포기는 시각을 쓰고 이미 포기했으면 그대로,
 * 되돌리기는 칸을 그대로 둔 채 포기 표시만 지움, 404·400, 보드·내 찜 반영, 사전규격 찜 (케이스 1~9).
 */
class PlanGiveUpTest extends WatchApiTestBase {

  private static final String GAVE_UP_AT = "2026-11-30 12:00:00";

  // ───────── 도우미 ─────────

  /** 포기 POST. authorization이 null이면 헤더 없음. 경로 값은 템플릿 변수로 넘긴다. */
  private ResultActions postGiveUp(String authorization, Object watchId) throws Exception {
    return send(post("/api/plans/{watchId}/give-up", watchId), authorization);
  }

  /** 되돌리기 DELETE. */
  private ResultActions deleteGiveUp(String authorization, Object watchId) throws Exception {
    return send(delete("/api/plans/{watchId}/give-up", watchId), authorization);
  }

  private ResultActions call(String method, String authorization, Object watchId) throws Exception {
    return "POST".equals(method)
        ? postGiveUp(authorization, watchId)
        : deleteGiveUp(authorization, watchId);
  }

  private ResultActions send(MockHttpServletRequestBuilder request, String authorization)
      throws Exception {
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    return mockMvc.perform(request);
  }

  private ResultActions patchStage(String authorization, long watchId, String stage)
      throws Exception {
    return mockMvc.perform(
        patch("/api/plans/{watchId}/stage", watchId)
            .header("Authorization", authorization)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"stage\":\"%s\"}".formatted(stage)));
  }

  private JsonNode json(ResultActions result) throws Exception {
    return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
  }

  /** 보드 GET에서 그 watchId의 카드. 없으면 null. */
  private JsonNode boardCard(String authorization, long watchId) throws Exception {
    JsonNode items =
        json(mockMvc.perform(get("/api/plans").header("Authorization", authorization)))
            .path("data")
            .path("items");
    for (JsonNode item : items) {
      if (item.path("watchId").asLong() == watchId) {
        return item;
      }
    }
    return null;
  }

  /** 내 찜 GET에서 그 watchId의 항목. 없으면 null. */
  private JsonNode myWatchItem(String authorization, long watchId) throws Exception {
    JsonNode items =
        json(mockMvc.perform(get("/api/watches").header("Authorization", authorization)))
            .path("data")
            .path("items");
    for (JsonNode item : items) {
      if (item.path("watchId").asLong() == watchId) {
        return item;
      }
    }
    return null;
  }

  private List<Map<String, Object>> checklistOf(long watchId) {
    return jdbc.queryForList(
        "SELECT title, done FROM plan_checklist_item WHERE watch_id = ? ORDER BY sort_order",
        watchId);
  }

  private void 응답은_400_INVALID_INPUT(ResultActions r) throws Exception {
    r.andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  private void 응답은_404_WATCH_NOT_FOUND(ResultActions r) throws Exception {
    r.andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("WATCH_NOT_FOUND"));
  }

  // ───────── 1~2 포기 ─────────

  // 1
  @Test
  @DisplayName(
      "[1] 같은 회사 이영희가 포기하면 200 { watchId, gaveUpAt }이고 DB gave_up_at이 같은 시각, status 그대로, updated_by가 이영희다")
  void 같은_회사_회원이_포기하면_200과_포기_시각을_준다() throws Exception {
    // Given 김철수가 찜한 PREP 칸의 공고
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM, "PREP", null, null);

    // When 이영희가 포기
    ResultActions result = postGiveUp(이영희(), watchId);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.watchId").value(watchId))
        .andExpect(jsonPath("$.data.gaveUpAt").value("2026-12-03T10:00:00+09:00"));
    Map<String, Object> row = watchRow(watchId);
    assertThat(String.valueOf(row.get("GAVE_UP_AT"))).startsWith("2026-12-03 10:00:00");
    assertThat(row.get("STATUS")).isEqualTo("PREP");
    assertThat(asLong(row.get("UPDATED_BY"))).isEqualTo(LEE);
  }

  // 2
  @Test
  @DisplayName("[2] 이미 포기한 찜을 다시 포기하면 200이고 gaveUpAt·updated_by가 처음 그대로다")
  void 이미_포기한_찜을_다시_포기하면_처음_시각이_그대로다() throws Exception {
    // Given 11/30 12:00에 김철수가 이미 포기한 찜
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM, "NOTICE", GAVE_UP_AT, null);
    Map<String, Object> before = watchRow(watchId);

    // When 이영희가 다시 포기
    ResultActions result = postGiveUp(이영희(), watchId);

    // Then 응답은 처음 시각, 행은 그대로 (updated_by도 김철수)
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.watchId").value(watchId))
        .andExpect(jsonPath("$.data.gaveUpAt").value("2026-11-30T12:00:00+09:00"));
    assertThat(watchRow(watchId)).isEqualTo(before);
    assertThat(asLong(watchRow(watchId).get("UPDATED_BY"))).isEqualTo(KIM);
  }

  // ───────── 3~4 되돌리기 ─────────

  // 3
  @Test
  @DisplayName(
      "[3] 포기한 찜을 이영희가 되돌리면 200 { watchId, stage, gaveUpAt: null }이고 DB gave_up_at NULL, status BID, updated_by 이영희다")
  void 포기한_찜을_되돌리면_200과_stage를_준다() throws Exception {
    // Given 김철수가 포기한 BID 칸의 찜
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM, "BID", GAVE_UP_AT, null);

    // When 이영희가 되돌리기
    ResultActions result = deleteGiveUp(이영희(), watchId);

    // Then gaveUpAt은 키가 있고 값이 null
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.watchId").value(watchId))
        .andExpect(jsonPath("$.data.stage").value("BID"))
        .andExpect(jsonPath("$.data", hasKey("gaveUpAt")))
        .andExpect(jsonPath("$.data.gaveUpAt").value(nullValue()));
    Map<String, Object> row = watchRow(watchId);
    assertThat(row.get("GAVE_UP_AT")).isNull();
    assertThat(row.get("STATUS")).isEqualTo("BID");
    assertThat(asLong(row.get("UPDATED_BY"))).isEqualTo(LEE);
  }

  // 4
  @Test
  @DisplayName("[4] 포기하지 않은 찜을 되돌리면 200 같은 응답 모양이고 행이 그대로(updated_by 김철수)다")
  void 포기하지_않은_찜을_되돌리면_200이고_행이_그대로다() throws Exception {
    // Given 포기하지 않은 김철수의 찜
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM, "PREP", null, null);
    Map<String, Object> before = watchRow(watchId);

    // When 이영희가 되돌리기
    ResultActions result = deleteGiveUp(이영희(), watchId);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.watchId").value(watchId))
        .andExpect(jsonPath("$.data.stage").value("PREP"))
        .andExpect(jsonPath("$.data", hasKey("gaveUpAt")))
        .andExpect(jsonPath("$.data.gaveUpAt").value(nullValue()));
    assertThat(watchRow(watchId)).isEqualTo(before);
    assertThat(asLong(watchRow(watchId).get("UPDATED_BY"))).isEqualTo(KIM);
  }

  // ───────── 5 없음·남의 회사·경로 형식 ─────────

  // 5
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[5] 없는 watchId면 포기·되돌리기 모두 404 WATCH_NOT_FOUND다")
  @ValueSource(strings = {"POST", "DELETE"})
  void 없는_watchId면_404다(String method) throws Exception {
    // Given 찜이 하나도 없는 상태

    // When
    ResultActions result = call(method, 김철수(), 999_999L);

    // Then
    응답은_404_WATCH_NOT_FOUND(result);
  }

  // 5
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[5] 다른 회사(9002)의 찜이면 포기·되돌리기 모두 404 WATCH_NOT_FOUND이고 그 행은 그대로다")
  @ValueSource(strings = {"POST", "DELETE"})
  void 다른_회사의_찜이면_404이고_그대로다(String method) throws Exception {
    // Given 박민수 회사의 포기한 찜 (되돌리기도 바뀔 수 있는 상태)
    long otherWatchId = insertBidWatch(COMPANY_B, MAIN, PARK, "NOTICE", GAVE_UP_AT, null);
    Map<String, Object> before = watchRow(otherWatchId);

    // When 김철수가 호출
    ResultActions result = call(method, 김철수(), otherWatchId);

    // Then
    응답은_404_WATCH_NOT_FOUND(result);
    assertThat(watchRow(otherWatchId)).isEqualTo(before);
  }

  // 5
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[5] watchId가 숫자가 아니면 포기·되돌리기 모두 400 INVALID_INPUT이다")
  @ValueSource(strings = {"POST", "DELETE"})
  void watchId가_숫자가_아니면_400이다(String method) throws Exception {
    // Given 김철수 회사의 공고 찜
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    Map<String, Object> before = watchRow(watchId);

    // When
    ResultActions result = call(method, 김철수(), "abc");

    // Then
    응답은_400_INVALID_INPUT(result);
    assertThat(watchRow(watchId)).isEqualTo(before);
  }

  // ───────── 6 보드·내 찜 반영 ─────────

  // 6
  @Test
  @DisplayName("[6] 포기하면 보드에서 빠지고 내 찜에 gaveUpAt이 남으며, 되돌리면 같은 칸·체크리스트 1/2·메모 그대로 다시 나온다")
  void 포기하면_보드에서_빠지고_되돌리면_다시_나온다() throws Exception {
    // Given 체크리스트 2개(1개 완료)와 메모가 있는 찜
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM, "PREP", null, "제안서 12/2");
    insertChecklistItem(watchId, "서류 준비", 1);
    insertChecklistItem(watchId, "현장 설명회", 2);
    jdbc.update(
        "UPDATE plan_checklist_item SET done = TRUE WHERE watch_id = ? AND sort_order = 1",
        watchId);
    List<Map<String, Object>> itemsBefore = checklistOf(watchId);

    // When 포기
    postGiveUp(김철수(), watchId).andExpect(status().isOk());

    // Then 보드에서 빠지고 내 찜에는 gaveUpAt이 채워져 남는다
    assertThat(boardCard(김철수(), watchId)).isNull();
    JsonNode mine = myWatchItem(김철수(), watchId);
    assertThat(mine).isNotNull();
    assertThat(mine.path("gaveUpAt").asText()).isEqualTo("2026-12-03T10:00:00+09:00");

    // When 되돌리기
    deleteGiveUp(김철수(), watchId).andExpect(status().isOk());

    // Then 같은 칸, 완료 1 / 전체 2로 다시 나온다. 메모·항목은 그대로
    JsonNode card = boardCard(김철수(), watchId);
    assertThat(card).isNotNull();
    assertThat(card.path("stage").asText()).isEqualTo("PREP");
    assertThat(card.path("checklistDone").asInt()).isEqualTo(1);
    assertThat(card.path("checklistTotal").asInt()).isEqualTo(2);
    assertThat(watchRow(watchId).get("MEMO")).isEqualTo("제안서 12/2");
    assertThat(checklistOf(watchId)).hasSize(2).isEqualTo(itemsBefore);
  }

  // ───────── 7 칸 보존 ─────────

  // 7
  @Test
  @DisplayName("[7] NOTICE 찜을 PREP으로 옮긴 뒤 포기하고 되돌리면 stage가 PREP이다")
  void 옮긴_칸은_포기_되돌리기_뒤에도_유지된다() throws Exception {
    // Given NOTICE 칸의 공고 찜을 PREP으로 옮김
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    patchStage(김철수(), watchId, "PREP").andExpect(status().isOk());

    // When 포기 → 되돌리기
    postGiveUp(김철수(), watchId).andExpect(status().isOk());
    ResultActions result = deleteGiveUp(김철수(), watchId);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.stage").value("PREP"));
    assertThat(watchRow(watchId).get("STATUS")).isEqualTo("PREP");
  }

  // ───────── 8 사전규격 찜 ─────────

  // 8
  @Test
  @DisplayName("[8] 사전규격 찜도 포기·되돌리기 각각 200이고 stage가 PRE_SPEC이며 같은 회사의 다른 찜은 그대로다")
  void 사전규격_찜도_포기_되돌리기가_되고_다른_찜은_그대로다() throws Exception {
    // Given 사전규격 찜과 같은 회사의 다른 찜
    long preSpecWatchId = insertPreSpecWatch(COMPANY_A, PRE_SPEC, KIM);
    long otherWatchId = insertBidWatch(COMPANY_A, MAIN, KIM, "PREP", null, "다른 메모");
    Map<String, Object> otherBefore = watchRow(otherWatchId);

    // When 사전규격 찜을 포기
    postGiveUp(김철수(), preSpecWatchId)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.watchId").value(preSpecWatchId))
        .andExpect(jsonPath("$.data.gaveUpAt").value("2026-12-03T10:00:00+09:00"));

    // And 되돌리기
    deleteGiveUp(김철수(), preSpecWatchId)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.stage").value("PRE_SPEC"))
        .andExpect(jsonPath("$.data.gaveUpAt").value(nullValue()));

    // Then 다른 찜은 그대로
    assertThat(watchRow(otherWatchId)).isEqualTo(otherBefore);
  }

  // ───────── 9 인증 (회귀 보호) ─────────

  // 9
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[9] (회귀 보호) Access가 없거나 잘못되면 포기·되돌리기 모두 401이다 — 처음부터 통과하는 게 정상")
  @NullSource
  @ValueSource(strings = {"Bearer not.a.token"})
  void Access가_없거나_잘못되면_401이다(String authorization) throws Exception {
    // Given 포기한 김철수 회사의 찜
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM, "NOTICE", GAVE_UP_AT, null);
    Map<String, Object> before = watchRow(watchId);

    // When / Then
    postGiveUp(authorization, watchId).andExpect(status().isUnauthorized());
    deleteGiveUp(authorization, watchId).andExpect(status().isUnauthorized());
    assertThat(watchRow(watchId)).isEqualTo(before);
  }
}
