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

/**
 * FR-WATCH-01.2 사전규격 찜 {@code POST /api/watches/pre-specs/{preSpecNo}}. 회사 단위·번호 정리·멱등 (케이스
 * 1~7·9·10).
 */
class WatchPreSpecAddTest extends WatchApiTestBase {

  private void 응답은_201_PRE_SPEC(ResultActions r) throws Exception {
    r.andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.watchId").isNumber())
        .andExpect(jsonPath("$.data.stage").value("PRE_SPEC"));
  }

  // 1
  @Test
  @DisplayName("[1] 처음 찜하면 201과 watchId·PRE_SPEC을 주고 응답의 watchId가 DB 행의 id다")
  void 처음_찜하면_201과_watchId를_준다() throws Exception {
    // Given 찜이 없는 김철수

    // When
    ResultActions result = postPreSpecWatch(김철수(), PRE_SPEC);

    // Then
    List<Map<String, Object>> rows = watchRows(COMPANY_A);
    assertThat(rows).hasSize(1);
    result
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.watchId").value(asLong(rows.get(0).get("ID"))))
        .andExpect(jsonPath("$.data.stage").value("PRE_SPEC"));
  }

  // 1
  @Test
  @DisplayName("[1] 처음 찜하면 행이 사전규격번호·bid_no NULL·PRE_SPEC·만든 회원으로 한 개 생기고 포기·메모는 비어 있다")
  void 처음_찜하면_행의_칸이_정해진_값으로_채워진다() throws Exception {
    // Given 찜이 없는 김철수

    // When
    postPreSpecWatch(김철수(), PRE_SPEC);

    // Then
    List<Map<String, Object>> rows = watchRows(COMPANY_A);
    assertThat(rows).hasSize(1);
    Map<String, Object> row = rows.get(0);
    assertThat(asLong(row.get("COMPANY_ID"))).isEqualTo(COMPANY_A);
    assertThat(row.get("PRE_SPEC_NO")).isEqualTo(PRE_SPEC);
    assertThat(row.get("BID_NO")).isNull();
    assertThat(row.get("STATUS")).isEqualTo("PRE_SPEC");
    assertThat(row.get("GAVE_UP_AT")).isNull();
    assertThat(row.get("MEMO")).isNull();
    assertThat(asLong(row.get("CREATED_BY"))).isEqualTo(KIM);
    assertThat(asLong(row.get("UPDATED_BY"))).isEqualTo(KIM);
  }

  // 2
  @Test
  @DisplayName("[2] 같은 사전규격을 다시 찜하면 200으로 같은 watchId·PRE_SPEC을 주고 행은 하나다")
  void 이미_찜한_사전규격을_다시_찜하면_200이고_같은_값이다() throws Exception {
    // Given 김철수가 이미 찜함
    postPreSpecWatch(김철수(), PRE_SPEC);
    List<Map<String, Object>> before = watchRows(COMPANY_A);
    assertThat(before).hasSize(1);

    // When 같은 POST
    ResultActions result = postPreSpecWatch(김철수(), PRE_SPEC);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.watchId").value(asLong(before.get(0).get("ID"))))
        .andExpect(jsonPath("$.data.stage").value("PRE_SPEC"));
    assertThat(watchRows(COMPANY_A)).hasSize(1);
  }

  // 2
  @Test
  @DisplayName("[2] 같은 회사의 다른 회원(이영희)이 찜해도 200으로 같은 watchId를 주고 행·메모·단계·updated_by는 그대로다")
  void 같은_회사_다른_회원이_찜해도_200이고_행은_바뀌지_않는다() throws Exception {
    // Given 김철수가 메모와 함께 찜해 둔 9001 사전규격 찜
    long watchId = insertPreSpecWatch(COMPANY_A, PRE_SPEC, KIM, "메모 내용");
    Map<String, Object> before = watchRow(watchId);

    // When 이영희가 POST
    ResultActions result = postPreSpecWatch(이영희(), PRE_SPEC);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.watchId").value(watchId))
        .andExpect(jsonPath("$.data.stage").value("PRE_SPEC"));
    Map<String, Object> after = watchRow(watchId);
    assertThat(after).isEqualTo(before);
    assertThat(after.get("MEMO")).isEqualTo("메모 내용");
    assertThat(after.get("STATUS")).isEqualTo("PRE_SPEC");
    assertThat(asLong(after.get("UPDATED_BY"))).isEqualTo(KIM);
    assertThat(watchRows(COMPANY_A)).hasSize(1);
  }

  // 3
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[3] 소문자·앞뒤 공백(전각 공백 포함) 번호는 정리해 찜하고 pre_spec_no는 대문자 정리본이다")
  @ValueSource(strings = {" r26bd00271700 ", "　r26bd00271700　"})
  void 소문자와_앞뒤_공백이_있는_번호는_정리해서_찜한다(String raw) throws Exception {
    // Given 찜이 없는 김철수

    // When
    ResultActions result = postPreSpecWatch(김철수(), raw);

    // Then
    응답은_201_PRE_SPEC(result);
    List<Map<String, Object>> rows = watchRows(COMPANY_A);
    assertThat(rows).hasSize(1);
    assertThat(rows.get(0).get("PRE_SPEC_NO")).isEqualTo(PRE_SPEC);
  }

  // 4
  @ParameterizedTest(name = "{displayName} (길이 {0})")
  @DisplayName("[4] 정리 뒤 비었거나 20자를 넘는 번호는 400 INVALID_INPUT이고 행이 생기지 않는다")
  @ValueSource(strings = {"   ", "R26BD0000000000000000"})
  void 정리_뒤_비었거나_20자를_넘으면_400이다(String raw) throws Exception {
    // Given 찜이 없는 김철수

    // When
    ResultActions result = postPreSpecWatch(김철수(), raw);

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertThat(watchCount()).isZero();
  }

  // 5
  @Test
  @DisplayName("[5] 없는 사전규격은 404 PRE_SPEC_NOT_FOUND(메시지 포함)이고 행이 생기지 않는다")
  void 없는_사전규격은_404이다() throws Exception {
    // Given 형식은 맞지만 DB에 없는 번호

    // When
    ResultActions result = postPreSpecWatch(김철수(), PRE_SPEC_ABSENT);

    // Then
    result
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("PRE_SPEC_NOT_FOUND"))
        .andExpect(jsonPath("$.error.message").value("사전규격을 찾을 수 없습니다."));
    assertThat(watchCount()).isZero();
  }

  // 6
  @Test
  @DisplayName("[6] 본공고가 연결된 사전규격도 201로 찜하고 bid_no는 NULL이다")
  void 본공고가_연결된_사전규격도_찜할_수_있다() throws Exception {
    // Given bid_notice_nos가 있는 사전규격
    insertPreSpec(PRE_SPEC_LINKED, "2026-12-20 18:00:00", MAIN);

    // When
    ResultActions result = postPreSpecWatch(김철수(), PRE_SPEC_LINKED);

    // Then
    응답은_201_PRE_SPEC(result);
    List<Map<String, Object>> rows = watchRows(COMPANY_A);
    assertThat(rows).hasSize(1);
    assertThat(rows.get(0).get("PRE_SPEC_NO")).isEqualTo(PRE_SPEC_LINKED);
    assertThat(rows.get(0).get("BID_NO")).isNull();
  }

  // 6
  @Test
  @DisplayName("[6] 의견 등록 마감이 지난 사전규격도 201로 찜하고 bid_no는 NULL이다")
  void 의견_마감이_지난_사전규격도_찜할_수_있다() throws Exception {
    // Given 의견 마감이 NOW(2026-12-03) 이전
    insertPreSpec(PRE_SPEC_PAST, "2026-11-20 18:00:00", null);

    // When
    ResultActions result = postPreSpecWatch(김철수(), PRE_SPEC_PAST);

    // Then
    응답은_201_PRE_SPEC(result);
    List<Map<String, Object>> rows = watchRows(COMPANY_A);
    assertThat(rows).hasSize(1);
    assertThat(rows.get(0).get("BID_NO")).isNull();
  }

  // 6
  @Test
  @DisplayName("[6] 의견 등록 마감이 NULL인 사전규격도 201로 찜하고 bid_no는 NULL이다")
  void 의견_마감이_없는_사전규격도_찜할_수_있다() throws Exception {
    // Given 바탕의 PRE_SPEC은 opinion_close_at이 NULL

    // When
    ResultActions result = postPreSpecWatch(김철수(), PRE_SPEC);

    // Then
    응답은_201_PRE_SPEC(result);
    assertThat(watchRows(COMPANY_A).get(0).get("BID_NO")).isNull();
  }

  // 7
  @Test
  @DisplayName("[7] 다른 회사가 이미 찜한 사전규격도 201로 찜하고 watchId가 다르며 행은 두 개다")
  void 다른_회사가_찜한_사전규격도_우리_회사는_새로_찜한다() throws Exception {
    // Given 9001이 찜함
    long watchIdA = insertPreSpecWatch(COMPANY_A, PRE_SPEC, KIM);

    // When 박민수(9002)가 POST
    ResultActions result = postPreSpecWatch(박민수(), PRE_SPEC);

    // Then
    result
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.watchId").value(not(watchIdA)))
        .andExpect(jsonPath("$.data.stage").value("PRE_SPEC"));
    assertThat(watchCount()).isEqualTo(2);
    assertThat(watchCountOfPreSpec(COMPANY_B, PRE_SPEC)).isEqualTo(1);
  }

  // 9
  @Test
  @DisplayName("[9] 찜하면 plan_checklist_item 기본 항목 4개가 만들어진다 (FR-PLAN-02.5가 뒤집음)")
  void 찜하면_기본_항목_4개가_만들어진다() throws Exception {
    // Given 찜이 없는 김철수

    // When
    ResultActions result = postPreSpecWatch(김철수(), PRE_SPEC);

    // Then 찜은 생겼고 체크리스트는 4 (FR-PLAN-02.5)
    result.andExpect(status().isCreated());
    assertThat(watchCountOfPreSpec(COMPANY_A, PRE_SPEC)).isEqualTo(1);
    assertThat(checklistCount()).isEqualTo(4);
  }

  // 10 (회귀 보호)
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[10] Access가 없거나 잘못되면 POST는 401 UNAUTHORIZED이고 행은 그대로다")
  @NullSource
  @ValueSource(strings = {"Bearer abc"})
  void 헤더가_없거나_잘못된_토큰이면_401이다(String authorization) throws Exception {
    // Given 9001 사전규격 찜 한 개
    insertPreSpecWatch(COMPANY_A, PRE_SPEC, KIM);

    // When
    ResultActions result = postPreSpecWatch(authorization, PRE_SPEC);

    // Then
    result
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    assertThat(watchCount()).isEqualTo(1);
  }
}
