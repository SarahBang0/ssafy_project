package com.ssafy.bidalarm.watch.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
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
 * FR-WATCH-01.2 사전규격 찜 해제 {@code DELETE /api/watches/pre-specs/{preSpecNo}}. 회사 단위·멱등·CASCADE (케이스
 * 10~14).
 */
class WatchPreSpecRemoveTest extends WatchApiTestBase {

  private void 응답은_200_data_null(ResultActions r) throws Exception {
    r.andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data").value(nullValue()));
  }

  // 10 (회귀 보호)
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[10] Access가 없거나 잘못되면 DELETE도 401 UNAUTHORIZED이고 행은 그대로다")
  @NullSource
  @ValueSource(strings = {"Bearer abc"})
  void 헤더가_없거나_잘못된_토큰이면_401이고_찜은_남는다(String authorization) throws Exception {
    // Given 9001 사전규격 찜 한 개
    insertPreSpecWatch(COMPANY_A, PRE_SPEC, KIM);

    // When
    ResultActions result = deletePreSpecWatch(authorization, PRE_SPEC);

    // Then
    result
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    assertThat(watchCount()).isEqualTo(1);
  }

  // 11
  @Test
  @DisplayName("[11] 찜한 사전규격을 해제하면 200 data null이고 watch 행이 지워진다")
  void 찜을_해제하면_200이고_행이_지워진다() throws Exception {
    // Given 9001 사전규격 찜 + 체크리스트 2개
    long watchId = insertPreSpecWatch(COMPANY_A, PRE_SPEC, KIM);
    insertChecklistItem(watchId, "서류 확인", 1);
    insertChecklistItem(watchId, "제안서", 2);

    // When
    ResultActions result = deletePreSpecWatch(김철수(), PRE_SPEC);

    // Then
    응답은_200_data_null(result);
    assertThat(watchCountOfPreSpec(COMPANY_A, PRE_SPEC)).isZero();
  }

  // 11
  @Test
  @DisplayName("[11] 찜을 해제하면 그 찜의 체크리스트도 함께 지워진다 (FK CASCADE)")
  void 찜을_해제하면_체크리스트도_함께_지워진다() throws Exception {
    // Given 9001 사전규격 찜 + 체크리스트 2개
    long watchId = insertPreSpecWatch(COMPANY_A, PRE_SPEC, KIM);
    insertChecklistItem(watchId, "서류 확인", 1);
    insertChecklistItem(watchId, "제안서", 2);
    assertThat(checklistCount()).isEqualTo(2);

    // When
    ResultActions result = deletePreSpecWatch(김철수(), PRE_SPEC);

    // Then 해제는 성공했고 체크리스트는 0
    result.andExpect(status().isOk());
    assertThat(checklistCount()).isZero();
  }

  // 12
  @Test
  @DisplayName("[12] 찜하지 않은 사전규격을 해제해도 200 data null이다")
  void 찜하지_않은_사전규격을_해제해도_200이다() throws Exception {
    // Given PRE_SPEC은 있고 찜은 없음

    // When
    ResultActions result = deletePreSpecWatch(김철수(), PRE_SPEC);

    // Then
    응답은_200_data_null(result);
    assertThat(watchCount()).isZero();
  }

  // 12
  @Test
  @DisplayName("[12] 존재하지 않는 사전규격번호(형식은 맞음)를 해제해도 200 data null이다")
  void 없는_사전규격번호를_해제해도_200이다() throws Exception {
    // Given DB에 없는 번호

    // When
    ResultActions result = deletePreSpecWatch(김철수(), PRE_SPEC_ABSENT);

    // Then
    응답은_200_data_null(result);
  }

  // 12
  @Test
  @DisplayName("[12] 이미 해제한 사전규격을 한 번 더 해제해도 200 data null이다")
  void 두_번째_해제도_200이다() throws Exception {
    // Given 9001 찜을 한 번 해제함
    insertPreSpecWatch(COMPANY_A, PRE_SPEC, KIM);
    deletePreSpecWatch(김철수(), PRE_SPEC).andExpect(status().isOk());

    // When 두 번째 DELETE
    ResultActions result = deletePreSpecWatch(김철수(), PRE_SPEC);

    // Then
    응답은_200_data_null(result);
    assertThat(watchCountOfPreSpec(COMPANY_A, PRE_SPEC)).isZero();
  }

  // 13
  @Test
  @DisplayName("[13] 소문자·앞뒤 공백 번호로 해제하면 정리해서 200이고 지워진다")
  void 공백이_있는_번호로도_해제된다() throws Exception {
    // Given 9001 사전규격 찜
    insertPreSpecWatch(COMPANY_A, PRE_SPEC, KIM);

    // When
    ResultActions result = deletePreSpecWatch(김철수(), " r26bd00271700 ");

    // Then
    응답은_200_data_null(result);
    assertThat(watchCountOfPreSpec(COMPANY_A, PRE_SPEC)).isZero();
  }

  // 13
  @ParameterizedTest(name = "{displayName} (길이 {0})")
  @DisplayName("[13] 정리 뒤 비었거나 20자를 넘는 번호는 400 INVALID_INPUT이고 찜은 그대로다")
  @ValueSource(strings = {"   ", "R26BD0000000000000000"})
  void 정리_뒤_비었거나_20자를_넘으면_400이고_찜은_남는다(String raw) throws Exception {
    // Given 9001 사전규격 찜
    insertPreSpecWatch(COMPANY_A, PRE_SPEC, KIM);

    // When
    ResultActions result = deletePreSpecWatch(김철수(), raw);

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertThat(watchCountOfPreSpec(COMPANY_A, PRE_SPEC)).isEqualTo(1);
  }

  // 14
  @Test
  @DisplayName("[14] 9001이 사전규격 찜을 해제해도 9002의 같은 사전규격 찜과 9001의 공고 찜(pre_spec_no NULL)은 남는다")
  void 해제해도_다른_회사_찜과_공고_찜은_남는다() throws Exception {
    // Given 9001 사전규격 찜·9001 공고 찜·9002 사전규격 찜
    insertPreSpecWatch(COMPANY_A, PRE_SPEC, KIM);
    long bidWatchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    long otherCompanyWatchId = insertPreSpecWatch(COMPANY_B, PRE_SPEC, PARK);

    // When 김철수가 사전규격을 DELETE
    ResultActions result = deletePreSpecWatch(김철수(), PRE_SPEC);

    // Then 9001 사전규격 찜만 지워지고 나머지 둘이 남는다
    result.andExpect(status().isOk());
    assertThat(watchCountOfPreSpec(COMPANY_A, PRE_SPEC)).isZero();
    List<Map<String, Object>> rowsA = watchRows(COMPANY_A);
    assertThat(rowsA).extracting(row -> asLong(row.get("ID"))).containsExactly(bidWatchId);
    assertThat(watchRows(COMPANY_B))
        .extracting(row -> asLong(row.get("ID")))
        .containsExactly(otherCompanyWatchId);
  }
}
