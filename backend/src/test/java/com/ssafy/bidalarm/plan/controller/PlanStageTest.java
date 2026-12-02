package com.ssafy.bidalarm.plan.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.plan.mapper.PlanStageMapper;
import com.ssafy.bidalarm.watch.controller.WatchApiTestBase;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FR-PLAN-01.4 칸 옮기기 {@code PATCH /api/plans/{watchId}/stage}. 어느 칸에서 어느 칸으로든 옮김, 같은 칸 멱등, 입력 400은
 * DB를 안 부름, 404(없음·남의 회사) → 409(포기), 검증 순서 400 → 404 → 409, 다른 값 보존 (케이스 1~9).
 */
class PlanStageTest extends WatchApiTestBase {

  private static final String GAVE_UP_AT = "2026-11-30 12:00:00";

  @MockitoSpyBean PlanStageMapper planStageMapper;

  // ───────── 도우미 ─────────

  /** 칸 옮기기 PATCH. 경로 값은 템플릿 변수로 넘긴다. authorization·body가 null이면 헤더·본문(Content-Type 포함) 없음. */
  private ResultActions patchStage(String authorization, Object watchId, String body)
      throws Exception {
    MockHttpServletRequestBuilder request = patch("/api/plans/{watchId}/stage", watchId);
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    if (body != null) {
      request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
    return mockMvc.perform(request);
  }

  private static String stageBody(String stage) {
    return "{\"stage\":\"%s\"}".formatted(stage);
  }

  private String statusOf(long watchId) {
    return (String) watchRow(watchId).get("STATUS");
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

  private void 응답은_409_WATCH_GAVE_UP(ResultActions r) throws Exception {
    r.andExpect(status().isConflict())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("WATCH_GAVE_UP"));
  }

  /** 포기한 공고 찜 한 행. */
  private long insertGaveUpWatch(long companyId, long memberId) {
    return insertBidWatch(companyId, MAIN, memberId, "NOTICE", GAVE_UP_AT, null);
  }

  // ───────── 1~3 정상·경계 ─────────

  // 1
  @Test
  @DisplayName(
      "[1] 같은 회사 이영희가 PREP로 옮기면 200 { watchId, stage }이고 DB status가 PREP, updated_by가 이영희다")
  void 같은_회사_회원이_칸을_옮기면_200과_watchId_stage를_준다() throws Exception {
    // Given 김철수가 찜한 NOTICE 칸의 공고
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);

    // When 같은 회사 이영희가 PREP로 PATCH
    ResultActions result = patchStage(이영희(), watchId, stageBody("PREP"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.watchId").value(watchId))
        .andExpect(jsonPath("$.data.stage").value("PREP"));
    Map<String, Object> row = watchRow(watchId);
    assertThat(row.get("STATUS")).isEqualTo("PREP");
    assertThat(asLong(row.get("UPDATED_BY"))).isEqualTo(LEE);
  }

  // 2
  @ParameterizedTest(name = "{displayName} ({0} → {1})")
  @DisplayName("[2] 공고 찜은 뒤로 가기·건너뛰기도 각각 200이고 DB에 반영된다")
  @CsvSource({"BID,NOTICE", "NOTICE,RESULT"})
  void 공고_찜은_앞뒤_건너뛰기_모두_옮겨진다(String from, String to) throws Exception {
    // Given 그 칸에 있는 공고 찜
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM, from, null, null);

    // When
    ResultActions result = patchStage(김철수(), watchId, stageBody(to));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.watchId").value(watchId))
        .andExpect(jsonPath("$.data.stage").value(to));
    assertThat(statusOf(watchId)).isEqualTo(to);
  }

  // 2
  @Test
  @DisplayName("[2] 사전규격 찜도 PRE_SPEC에서 RESULT로 건너뛰어 옮겨진다")
  void 사전규격_찜도_RESULT로_건너뛰어_옮겨진다() throws Exception {
    // Given 사전규격 칸의 사전규격 찜
    long watchId = insertPreSpecWatch(COMPANY_A, PRE_SPEC, KIM);

    // When
    ResultActions result = patchStage(김철수(), watchId, stageBody("RESULT"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.watchId").value(watchId))
        .andExpect(jsonPath("$.data.stage").value("RESULT"));
    assertThat(statusOf(watchId)).isEqualTo("RESULT");
  }

  // 3
  @Test
  @DisplayName("[3] 지금 칸과 같은 값(PREP → PREP)이면 200이고 status가 그대로다")
  void 지금_칸과_같은_값이면_200이고_그대로다() throws Exception {
    // Given PREP 칸의 공고 찜
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM, "PREP", null, null);

    // When 같은 칸으로 PATCH
    ResultActions result = patchStage(김철수(), watchId, stageBody("PREP"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.watchId").value(watchId))
        .andExpect(jsonPath("$.data.stage").value("PREP"));
    assertThat(statusOf(watchId)).isEqualTo("PREP");
  }

  // ───────── 4 잘못된 stage ─────────

  private static Stream<Arguments> invalidBodies() {
    return Stream.of(
        Arguments.of("소문자 prep", "{\"stage\":\"prep\"}"),
        Arguments.of("앞 공백", "{\"stage\":\" PREP\"}"),
        Arguments.of("뒤 공백", "{\"stage\":\"PREP \"}"),
        Arguments.of("없는 칸 DONE", "{\"stage\":\"DONE\"}"),
        Arguments.of("빈 문자열", "{\"stage\":\"\"}"),
        Arguments.of("키 없음", "{}"),
        Arguments.of("null", "{\"stage\":null}"),
        Arguments.of("본문 없음", null));
  }

  // 4
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[4] stage가 잘못되면 400 INVALID_INPUT이고 행이 그대로이며 칸 옮기기 매퍼를 부르지 않는다")
  @MethodSource("invalidBodies")
  void stage가_잘못되면_400이고_DB를_부르지_않는다(String label, String body) throws Exception {
    // Given 김철수 회사의 공고 찜
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    Map<String, Object> before = watchRow(watchId);

    // When
    ResultActions result = patchStage(김철수(), watchId, body);

    // Then
    응답은_400_INVALID_INPUT(result);
    assertThat(watchRow(watchId)).isEqualTo(before);
    verifyNoInteractions(planStageMapper);
  }

  // ───────── 5 없음·남의 회사·경로 형식 ─────────

  // 5
  @Test
  @DisplayName("[5] 없는 watchId면 404 WATCH_NOT_FOUND다")
  void 없는_watchId면_404다() throws Exception {
    // Given 찜이 하나도 없는 상태

    // When
    ResultActions result = patchStage(김철수(), 999_999L, stageBody("PREP"));

    // Then
    응답은_404_WATCH_NOT_FOUND(result);
  }

  // 5
  @Test
  @DisplayName("[5] 다른 회사(9002)의 찜이면 404 WATCH_NOT_FOUND이고 그 행은 그대로다")
  void 다른_회사의_찜이면_404이고_그대로다() throws Exception {
    // Given 박민수 회사의 찜
    long otherWatchId = insertBidWatch(COMPANY_B, MAIN, PARK);
    Map<String, Object> before = watchRow(otherWatchId);

    // When 김철수가 PATCH
    ResultActions result = patchStage(김철수(), otherWatchId, stageBody("PREP"));

    // Then
    응답은_404_WATCH_NOT_FOUND(result);
    assertThat(watchRow(otherWatchId)).isEqualTo(before);
  }

  // 5
  @Test
  @DisplayName("[5] watchId가 숫자가 아니면 400 INVALID_INPUT이다")
  void watchId가_숫자가_아니면_400이다() throws Exception {
    // Given 김철수 회사의 공고 찜
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    Map<String, Object> before = watchRow(watchId);

    // When
    ResultActions result = patchStage(김철수(), "abc", stageBody("PREP"));

    // Then
    응답은_400_INVALID_INPUT(result);
    assertThat(watchRow(watchId)).isEqualTo(before);
  }

  // ───────── 6 포기 ─────────

  // 6
  @Test
  @DisplayName("[6] 포기한 찜이면 409 WATCH_GAVE_UP이고 status·gave_up_at이 그대로다")
  void 포기한_찜이면_409이고_그대로다() throws Exception {
    // Given 포기한 공고 찜
    long watchId = insertGaveUpWatch(COMPANY_A, KIM);
    Map<String, Object> before = watchRow(watchId);

    // When
    ResultActions result = patchStage(김철수(), watchId, stageBody("PREP"));

    // Then
    응답은_409_WATCH_GAVE_UP(result);
    assertThat(watchRow(watchId)).isEqualTo(before);
  }

  // ───────── 7 검증 순서 ─────────

  // 7
  @Test
  @DisplayName("[7] 없는 찜 + 틀린 stage면 404가 아니라 400이다")
  void 없는_찜과_틀린_stage면_400이다() throws Exception {
    // Given 찜이 없는 상태

    // When
    ResultActions result = patchStage(김철수(), 999_999L, stageBody("DONE"));

    // Then
    응답은_400_INVALID_INPUT(result);
  }

  // 7
  @Test
  @DisplayName("[7] 포기한 찜 + 틀린 stage면 409가 아니라 400이다")
  void 포기한_찜과_틀린_stage면_400이다() throws Exception {
    // Given 포기한 공고 찜
    long watchId = insertGaveUpWatch(COMPANY_A, KIM);

    // When
    ResultActions result = patchStage(김철수(), watchId, stageBody("DONE"));

    // Then
    응답은_400_INVALID_INPUT(result);
  }

  // 7
  @Test
  @DisplayName("[7] 다른 회사의 포기한 찜 + 맞는 stage면 409가 아니라 404다")
  void 다른_회사의_포기한_찜이면_409가_아니라_404다() throws Exception {
    // Given 박민수 회사의 포기한 찜
    long otherWatchId = insertGaveUpWatch(COMPANY_B, PARK);

    // When 김철수가 PATCH
    ResultActions result = patchStage(김철수(), otherWatchId, stageBody("PREP"));

    // Then
    응답은_404_WATCH_NOT_FOUND(result);
  }

  // ───────── 8 다른 값 보존 ─────────

  // 8
  @Test
  @DisplayName("[8] 옮겨도 gave_up_at·memo·체크리스트 항목(제목·완료)과 같은 회사 다른 찜의 status는 그대로다")
  void 옮겨도_메모_체크리스트_다른_찜은_그대로다() throws Exception {
    // Given 메모와 체크리스트 2개(하나 완료)가 있는 찜 + 같은 회사의 다른 찜
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM, "NOTICE", null, "제안서 12/2");
    insertChecklistItem(watchId, "서류 준비", 1);
    insertChecklistItem(watchId, "현장 설명회", 2);
    jdbc.update(
        "UPDATE plan_checklist_item SET done = TRUE WHERE watch_id = ? AND sort_order = 1",
        watchId);
    long otherWatchId = insertBidWatch(COMPANY_A, CLOSED, KIM, "BID", null, null);
    List<Map<String, Object>> itemsBefore = checklistOf(watchId);
    Object otherStatusBefore = watchRow(otherWatchId).get("STATUS");

    // When 첫 찜을 PREP로
    ResultActions result = patchStage(김철수(), watchId, stageBody("PREP"));

    // Then 칸만 바뀌고 나머지는 그대로
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.stage").value("PREP"));
    Map<String, Object> row = watchRow(watchId);
    assertThat(row.get("STATUS")).isEqualTo("PREP");
    assertThat(row.get("GAVE_UP_AT")).isNull();
    assertThat(row.get("MEMO")).isEqualTo("제안서 12/2");
    assertThat(checklistOf(watchId)).hasSize(2).isEqualTo(itemsBefore);
    assertThat(watchRow(otherWatchId).get("STATUS")).isEqualTo(otherStatusBefore).isEqualTo("BID");
  }

  private List<Map<String, Object>> checklistOf(long watchId) {
    return jdbc.queryForList(
        "SELECT title, done FROM plan_checklist_item WHERE watch_id = ? ORDER BY sort_order",
        watchId);
  }

  // ───────── 9 인증 (회귀 보호) ─────────

  // 9
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[9] (회귀 보호) Access가 없거나 잘못되면 401이다 — 처음부터 통과하는 게 정상")
  @NullSource
  @ValueSource(strings = {"Bearer not.a.token"})
  void Access가_없거나_잘못되면_401이다(String authorization) throws Exception {
    // Given 김철수 회사의 공고 찜
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = patchStage(authorization, watchId, stageBody("PREP"));

    // Then
    result.andExpect(status().isUnauthorized());
    assertThat(statusOf(watchId)).isEqualTo("NOTICE");
  }
}
