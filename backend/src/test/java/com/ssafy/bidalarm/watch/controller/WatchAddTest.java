package com.ssafy.bidalarm.watch.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.ResultActions;

/** FR-WATCH-01.1 공고 찜 {@code POST /api/watches/{bidNo}}. 회사 단위·번호 정리·멱등 (케이스 1~12). */
class WatchAddTest extends WatchApiTestBase {

  private void 응답은_400_INVALID_INPUT(ResultActions r) throws Exception {
    r.andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  private void 응답은_201_NOTICE(ResultActions r) throws Exception {
    r.andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.watchId").isNumber())
        .andExpect(jsonPath("$.data.stage").value("NOTICE"));
  }

  // 1
  @Test
  @DisplayName("[1] 찜이 없으면 201과 watchId·NOTICE를 주고 응답의 watchId가 DB 행의 id다")
  void 처음_찜하면_201과_watchId를_준다() throws Exception {
    // Given 찜이 없는 김철수

    // When
    ResultActions result = postWatch(김철수(), MAIN);

    // Then
    List<Map<String, Object>> rows = watchRows(COMPANY_A);
    assertThat(rows).hasSize(1);
    result
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.watchId").value(asLong(rows.get(0).get("ID"))))
        .andExpect(jsonPath("$.data.stage").value("NOTICE"));
  }

  // 1
  @Test
  @DisplayName("[1] 처음 찜하면 행이 회사·공고번호·NOTICE·만든 회원으로 한 개 생기고 사전규격·포기·메모는 비어 있다")
  void 처음_찜하면_행의_칸이_정해진_값으로_채워진다() throws Exception {
    // Given 찜이 없는 김철수

    // When
    postWatch(김철수(), MAIN);

    // Then
    List<Map<String, Object>> rows = watchRows(COMPANY_A);
    assertThat(rows).hasSize(1);
    Map<String, Object> row = rows.get(0);
    assertThat(asLong(row.get("COMPANY_ID"))).isEqualTo(COMPANY_A);
    assertThat(row.get("BID_NO")).isEqualTo(MAIN);
    assertThat(row.get("PRE_SPEC_NO")).isNull();
    assertThat(row.get("STATUS")).isEqualTo("NOTICE");
    assertThat(row.get("GAVE_UP_AT")).isNull();
    assertThat(row.get("MEMO")).isNull();
    assertThat(asLong(row.get("CREATED_BY"))).isEqualTo(KIM);
    assertThat(asLong(row.get("UPDATED_BY"))).isEqualTo(KIM);
  }

  // 2
  @Test
  @DisplayName("[2] 같은 공고를 다시 찜하면 200으로 같은 watchId·NOTICE를 주고 행은 하나다")
  void 이미_찜한_공고를_다시_찜하면_200이고_같은_값이다() throws Exception {
    // Given 김철수가 이미 찜함
    postWatch(김철수(), MAIN);
    List<Map<String, Object>> before = watchRows(COMPANY_A);
    assertThat(before).hasSize(1);

    // When 같은 POST
    ResultActions result = postWatch(김철수(), MAIN);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.watchId").value(asLong(before.get(0).get("ID"))))
        .andExpect(jsonPath("$.data.stage").value("NOTICE"));
    assertThat(watchRows(COMPANY_A)).hasSize(1);
  }

  // 3
  @Test
  @DisplayName("[3] 같은 회사의 다른 회원이 찜해 둔 공고(PREP·메모·포기)를 찜하면 200으로 같은 watchId와 PREP를 준다")
  void 같은_회사_다른_회원이_찜한_공고는_200과_현재_단계를_준다() throws Exception {
    // Given 9001 찜이 PREP·메모·포기 상태 (김철수가 만듦)
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM, "PREP", "2026-11-30 12:00:00", "메모 내용");

    // When 이영희가 POST
    ResultActions result = postWatch(이영희(), MAIN);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.watchId").value(watchId))
        .andExpect(jsonPath("$.data.stage").value("PREP"));
    assertThat(watchRows(COMPANY_A)).hasSize(1);
  }

  // 3
  @Test
  @DisplayName("[3] 같은 회사의 다른 회원이 다시 찜해도 메모·단계·포기·updated_by는 그대로다")
  void 같은_회사_다른_회원이_다시_찜해도_행은_바뀌지_않는다() throws Exception {
    // Given 9001 찜이 PREP·메모·포기 상태 (김철수가 만듦)
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM, "PREP", "2026-11-30 12:00:00", "메모 내용");
    Map<String, Object> before = watchRow(watchId);

    // When 이영희가 POST
    ResultActions result = postWatch(이영희(), MAIN);

    // Then 200이고 행 전체가 그대로
    result.andExpect(status().isOk());
    Map<String, Object> after = watchRow(watchId);
    assertThat(after).isEqualTo(before);
    assertThat(after.get("STATUS")).isEqualTo("PREP");
    assertThat(after.get("MEMO")).isEqualTo("메모 내용");
    assertThat(after.get("GAVE_UP_AT")).isNotNull();
    assertThat(asLong(after.get("UPDATED_BY"))).isEqualTo(KIM);
    assertThat(watchRows(COMPANY_A)).hasSize(1);
  }

  // 4
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[4] 소문자·앞뒤 공백(전각 공백 포함) 번호는 정리해 찜하고 bid_no는 대문자 정리본이다")
  @ValueSource(strings = {" r26bk01736987 ", "　r26bk01736987　"})
  void 소문자와_앞뒤_공백이_있는_번호는_정리해서_찜한다(String raw) throws Exception {
    // Given 찜이 없는 김철수

    // When
    ResultActions result = postWatch(김철수(), raw);

    // Then
    응답은_201_NOTICE(result);
    List<Map<String, Object>> rows = watchRows(COMPANY_A);
    assertThat(rows).hasSize(1);
    assertThat(rows.get(0).get("BID_NO")).isEqualTo(MAIN);
  }

  // 5
  @ParameterizedTest(name = "{displayName} (길이 {0})")
  @DisplayName("[5] 정리 뒤 비었거나 20자를 넘는 번호는 400 INVALID_INPUT이고 행이 생기지 않는다")
  @ValueSource(strings = {"   ", "R26BK0000000000000000"})
  void 정리_뒤_비었거나_20자를_넘으면_400이다(String raw) throws Exception {
    // Given 찜이 없는 김철수

    // When
    ResultActions result = postWatch(김철수(), raw);

    // Then
    응답은_400_INVALID_INPUT(result);
    assertThat(watchCount()).isZero();
  }

  // 6
  @Test
  @DisplayName("[6] 번호가 정확히 20자인 공고는 201로 찜한다")
  void 번호가_20자인_공고는_찜할_수_있다() throws Exception {
    // Given 20자 번호 공고
    assertThat(LEN20).hasSize(20);

    // When
    ResultActions result = postWatch(김철수(), LEN20);

    // Then
    응답은_201_NOTICE(result);
    assertThat(watchCountOf(COMPANY_A, LEN20)).isEqualTo(1);
  }

  // 6
  @Test
  @DisplayName("[6] 앞뒤 공백까지 22자여도 정리 뒤 20자면 201로 찜한다")
  void 공백을_포함해_22자여도_정리_뒤_20자면_찜할_수_있다() throws Exception {
    // Given 20자 번호 공고, 앞뒤 공백 포함 22자
    String padded = " " + LEN20 + " ";
    assertThat(padded).hasSize(22);

    // When
    ResultActions result = postWatch(김철수(), padded);

    // Then
    응답은_201_NOTICE(result);
    assertThat(watchCountOf(COMPANY_A, LEN20)).isEqualTo(1);
  }

  // 7
  @Test
  @DisplayName("[7] 없는 공고번호는 404 BID_NOT_FOUND이고 행이 생기지 않는다")
  void 없는_공고번호는_404이다() throws Exception {
    // Given 형식은 맞지만 DB에 없는 번호

    // When
    ResultActions result = postWatch(김철수(), ABSENT);

    // Then
    result
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("BID_NOT_FOUND"));
    assertThat(watchCount()).isZero();
  }

  // 8
  @Test
  @DisplayName("[8] 다른 회사가 이미 찜한 공고도 201로 찜하고 watchId가 다르며 행은 두 개다")
  void 다른_회사가_찜한_공고도_우리_회사는_새로_찜한다() throws Exception {
    // Given 9001이 찜함
    long watchIdA = insertBidWatch(COMPANY_A, MAIN, KIM);

    // When 박민수(9002)가 POST
    ResultActions result = postWatch(박민수(), MAIN);

    // Then
    result
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.watchId").value(not(watchIdA)))
        .andExpect(jsonPath("$.data.stage").value("NOTICE"));
    assertThat(watchCount()).isEqualTo(2);
    assertThat(watchCountOf(COMPANY_B, MAIN)).isEqualTo(1);
  }

  // 10
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[10] 마감 지남·취소·정정 차수 공고도 각각 201로 찜한다")
  @ValueSource(strings = {CLOSED, CANCELED, MAIN})
  void 마감이_지났거나_취소되었거나_정정된_공고도_찜할_수_있다(String bidNo) throws Exception {
    // Given CLOSED 마감 지남 / CANCELED 최신 차수 취소 / MAIN 차수 000·정정 001

    // When
    ResultActions result = postWatch(김철수(), bidNo);

    // Then
    응답은_201_NOTICE(result);
    assertThat(watchCountOf(COMPANY_A, bidNo)).isEqualTo(1);
  }

  // 11
  @Test
  @DisplayName("[11] 찜하면 plan_checklist_item 기본 항목 4개가 만들어진다 (FR-PLAN-02.5가 뒤집음)")
  void 찜하면_기본_항목_4개가_만들어진다() throws Exception {
    // Given 찜이 없는 김철수

    // When
    ResultActions result = postWatch(김철수(), MAIN);

    // Then 찜은 생겼고 체크리스트는 4 (FR-PLAN-02.5)
    result.andExpect(status().isCreated());
    assertThat(watchCountOf(COMPANY_A, MAIN)).isEqualTo(1);
    assertThat(checklistCount()).isEqualTo(4);
  }

  // 12 (회귀 보호)
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[12] Access가 없거나 잘못되면 401 UNAUTHORIZED이고 행은 그대로다")
  @NullSource
  @ValueSource(strings = {"Bearer abc"})
  void 헤더가_없거나_잘못된_토큰이면_401이다(String authorization) throws Exception {
    // Given 9001 찜 한 개
    insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = postWatch(authorization, MAIN);

    // Then
    result
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    assertThat(watchCount()).isEqualTo(1);
  }
}
