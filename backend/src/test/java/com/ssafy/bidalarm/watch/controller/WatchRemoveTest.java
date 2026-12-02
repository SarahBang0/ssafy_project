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

/** FR-WATCH-01.1 공고 찜 해제 {@code DELETE /api/watches/{bidNo}}. 회사 단위·멱등·CASCADE (케이스 12~17). */
class WatchRemoveTest extends WatchApiTestBase {

  private void 응답은_200_data_null(ResultActions r) throws Exception {
    r.andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data").value(nullValue()));
  }

  // 12 (회귀 보호)
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[12] Access가 없거나 잘못되면 DELETE도 401 UNAUTHORIZED이고 행은 그대로다")
  @NullSource
  @ValueSource(strings = {"Bearer abc"})
  void 헤더가_없거나_잘못된_토큰이면_401이고_찜은_남는다(String authorization) throws Exception {
    // Given 9001 찜 한 개
    insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = deleteWatch(authorization, MAIN);

    // Then
    result
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    assertThat(watchCount()).isEqualTo(1);
  }

  // 13
  @Test
  @DisplayName("[13] 찜을 해제하면 200 data null이고 watch 행이 지워진다")
  void 찜을_해제하면_200이고_행이_지워진다() throws Exception {
    // Given 9001 찜 + 체크리스트 2개
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    insertChecklistItem(watchId, "서류 확인", 1);
    insertChecklistItem(watchId, "제안서", 2);

    // When
    ResultActions result = deleteWatch(김철수(), MAIN);

    // Then
    응답은_200_data_null(result);
    assertThat(watchCountOf(COMPANY_A, MAIN)).isZero();
  }

  // 13
  @Test
  @DisplayName("[13] 찜을 해제하면 그 찜의 체크리스트도 함께 지워진다 (FK CASCADE)")
  void 찜을_해제하면_체크리스트도_함께_지워진다() throws Exception {
    // Given 9001 찜 + 체크리스트 2개
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    insertChecklistItem(watchId, "서류 확인", 1);
    insertChecklistItem(watchId, "제안서", 2);
    assertThat(checklistCount()).isEqualTo(2);

    // When
    ResultActions result = deleteWatch(김철수(), MAIN);

    // Then 해제는 성공했고 체크리스트는 0
    result.andExpect(status().isOk());
    assertThat(checklistCount()).isZero();
  }

  // 14
  @Test
  @DisplayName("[14] 포기한 찜도 해제하면 200이고 지워진다")
  void 포기한_찜도_지워진다() throws Exception {
    // Given 포기한 9001 찜
    insertBidWatch(COMPANY_A, MAIN, KIM, "PREP", "2026-11-30 12:00:00", null);

    // When
    ResultActions result = deleteWatch(김철수(), MAIN);

    // Then
    result.andExpect(status().isOk());
    assertThat(watchCountOf(COMPANY_A, MAIN)).isZero();
  }

  // 14
  @Test
  @DisplayName("[14] 같은 회사의 다른 회원(이영희)이 만든 찜도 김철수가 해제하면 200이고 지워진다")
  void 같은_회사_다른_회원이_만든_찜도_지워진다() throws Exception {
    // Given 이영희가 만든 9001 찜
    insertBidWatch(COMPANY_A, MAIN, LEE);

    // When 김철수가 DELETE
    ResultActions result = deleteWatch(김철수(), MAIN);

    // Then
    result.andExpect(status().isOk());
    assertThat(watchCountOf(COMPANY_A, MAIN)).isZero();
  }

  // 15
  @Test
  @DisplayName("[15] 찜하지 않은 공고를 해제해도 200 data null이다")
  void 찜하지_않은_공고를_해제해도_200이다() throws Exception {
    // Given MAIN 공고는 있고 찜은 없음

    // When
    ResultActions result = deleteWatch(김철수(), MAIN);

    // Then
    응답은_200_data_null(result);
    assertThat(watchCount()).isZero();
  }

  // 15
  @Test
  @DisplayName("[15] 존재하지 않는 공고번호(형식은 맞음)를 해제해도 200 data null이다")
  void 없는_공고번호를_해제해도_200이다() throws Exception {
    // Given DB에 없는 번호

    // When
    ResultActions result = deleteWatch(김철수(), ABSENT);

    // Then
    응답은_200_data_null(result);
  }

  // 15
  @Test
  @DisplayName("[15] 이미 해제한 공고를 한 번 더 해제해도 200 data null이다")
  void 두_번째_해제도_200이다() throws Exception {
    // Given 9001 찜을 한 번 해제함
    insertBidWatch(COMPANY_A, MAIN, KIM);
    deleteWatch(김철수(), MAIN).andExpect(status().isOk());

    // When 두 번째 DELETE
    ResultActions result = deleteWatch(김철수(), MAIN);

    // Then
    응답은_200_data_null(result);
    assertThat(watchCountOf(COMPANY_A, MAIN)).isZero();
  }

  // 16
  @Test
  @DisplayName("[16] 소문자·앞뒤 공백 번호로 해제하면 정리해서 200이고 지워진다")
  void 공백이_있는_번호로도_해제된다() throws Exception {
    // Given 9001 찜
    insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = deleteWatch(김철수(), " r26bk01736987 ");

    // Then
    응답은_200_data_null(result);
    assertThat(watchCountOf(COMPANY_A, MAIN)).isZero();
  }

  // 16
  @ParameterizedTest(name = "{displayName} (길이 {0})")
  @DisplayName("[16] 정리 뒤 비었거나 20자를 넘는 번호는 400 INVALID_INPUT이고 찜은 그대로다")
  @ValueSource(strings = {"   ", "R26BK0000000000000000"})
  void 정리_뒤_비었거나_20자를_넘으면_400이고_찜은_남는다(String raw) throws Exception {
    // Given 9001 찜
    insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = deleteWatch(김철수(), raw);

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertThat(watchCountOf(COMPANY_A, MAIN)).isEqualTo(1);
  }

  // 17
  @Test
  @DisplayName("[17] 다른 회사(9002)가 해제해도 9001의 공고 찜과 사전규격 찜은 남는다")
  void 다른_회사가_해제해도_우리_회사_찜은_남는다() throws Exception {
    // Given 9001·9002 둘 다 MAIN 찜 + 9001 사전규격 찜
    long watchIdA = insertBidWatch(COMPANY_A, MAIN, KIM);
    insertBidWatch(COMPANY_B, MAIN, PARK);
    long preSpecWatchId = insertPreSpecWatch(COMPANY_A, PRE_SPEC, KIM);

    // When 박민수(9002)가 DELETE
    ResultActions result = deleteWatch(박민수(), MAIN);

    // Then 9002 것만 지워지고 9001 공고 찜·사전규격 찜이 남는다
    result.andExpect(status().isOk());
    assertThat(watchCountOf(COMPANY_B, MAIN)).isZero();
    List<Map<String, Object>> rowsA = watchRows(COMPANY_A);
    assertThat(rowsA)
        .extracting(row -> asLong(row.get("ID")))
        .containsExactlyInAnyOrder(watchIdA, preSpecWatchId);
  }

  // 17
  @Test
  @DisplayName("[17] 같은 회사가 공고 찜을 해제해도 그 회사의 사전규격 찜(bid_no NULL)은 남는다")
  void 같은_회사의_사전규격_찜은_공고_해제로_지워지지_않는다() throws Exception {
    // Given 9001이 MAIN 공고 찜 + 사전규격 찜
    insertBidWatch(COMPANY_A, MAIN, KIM);
    long preSpecWatchId = insertPreSpecWatch(COMPANY_A, PRE_SPEC, KIM);

    // When 김철수가 MAIN을 DELETE
    ResultActions result = deleteWatch(김철수(), MAIN);

    // Then 공고 찜만 지워지고 사전규격 찜 행은 남는다
    result.andExpect(status().isOk());
    assertThat(watchCountOf(COMPANY_A, MAIN)).isZero();
    assertThat(watchRows(COMPANY_A))
        .extracting(row -> asLong(row.get("ID")))
        .containsExactly(preSpecWatchId);
  }
}
