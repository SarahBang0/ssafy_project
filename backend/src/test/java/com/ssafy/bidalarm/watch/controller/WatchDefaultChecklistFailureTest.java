package com.ssafy.bidalarm.watch.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.plan.mapper.ChecklistMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-PLAN-02.5 [4] 항목 저장이 실패하면 찜도 함께 취소되고 500이다. 스파이가 컨텍스트를 바꾸므로 다른 케이스와 클래스를 나눴다. 항목 저장 메서드만 예외를
 * 던지게 하고, 찜 행이 없는지는 실제 DB로 본다.
 */
class WatchDefaultChecklistFailureTest extends WatchApiTestBase {

  @MockitoSpyBean ChecklistMapper checklistMapper;

  private void failItemInsert() {
    doThrow(new DataAccessResourceFailureException("항목 저장 실패(목)"))
        .when(checklistMapper)
        .insertDefaultItems(anyLong());
  }

  private void restoreItemInsert() {
    Mockito.reset(checklistMapper);
  }

  // 4 공고
  @Test
  @DisplayName("[4] 공고 찜의 항목 저장이 실패하면 500 INTERNAL_ERROR이고 watch에 행이 없으며, 풀고 다시 찜하면 201에 항목 4개다")
  void 공고_항목_저장이_실패하면_찜도_남지_않는다() throws Exception {
    // Given 항목 저장이 실패
    failItemInsert();

    // When
    ResultActions result = postWatch(김철수(), MAIN);

    // Then 500, 찜 행 없음
    result
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"));
    assertThat(watchCount()).isZero();

    // When 실패를 풀고 다시 찜
    restoreItemInsert();
    postWatch(김철수(), MAIN).andExpect(status().isCreated());

    // Then 항목 4개
    assertThat(checklistCount()).isEqualTo(4);
  }

  // 4 사전규격
  @Test
  @DisplayName("[4] 사전규격 찜의 항목 저장이 실패하면 500 INTERNAL_ERROR이고 watch에 행이 없으며, 풀고 다시 찜하면 201에 항목 4개다")
  void 사전규격_항목_저장이_실패하면_찜도_남지_않는다() throws Exception {
    // Given 항목 저장이 실패
    failItemInsert();

    // When
    ResultActions result = postPreSpecWatch(김철수(), PRE_SPEC);

    // Then 500, 찜 행 없음
    result
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"));
    assertThat(watchCount()).isZero();

    // When 실패를 풀고 다시 찜
    restoreItemInsert();
    postPreSpecWatch(김철수(), PRE_SPEC).andExpect(status().isCreated());

    // Then 항목 4개
    assertThat(checklistCount()).isEqualTo(4);
  }
}
