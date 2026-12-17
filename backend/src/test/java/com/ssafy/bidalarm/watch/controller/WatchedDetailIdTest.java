package com.ssafy.bidalarm.watch.controller;

import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** FR-WATCH-01.9 공고 상세 {@code GET /api/bids/{bidNo}}의 {@code watchId}. */
class WatchedDetailIdTest extends WatchApiTestBase {

  private static final String MEMO = "제안서 12/2";

  @MockitoSpyBean WatchMapper watchMapper;

  /** authorization이 null이면 헤더 없음. */
  private ResultActions getDetail(String authorization) throws Exception {
    MockHttpServletRequestBuilder request = get("/api/bids/" + MAIN);
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    return mockMvc.perform(request).andExpect(status().isOk());
  }

  @Test
  @DisplayName("[1] 다른 회사도 찜한 공고면 우리 회사 찜의 번호가 나오고 watched·memo는 그대로다")
  void 우리_회사_찜의_번호가_나온다() throws Exception {
    insertBidWatch(COMPANY_B, MAIN, PARK, "NOTICE", null, "박민수 회사 메모");
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM, "NOTICE", null, MEMO);

    getDetail(김철수())
        .andExpect(jsonPath("$.data.watchId").value(watchId))
        .andExpect(jsonPath("$.data.watched").value(true))
        .andExpect(jsonPath("$.data.memo").value(MEMO));
  }

  @Test
  @DisplayName("[2] 메모 없이 찜해도 번호는 나오고 memo만 null이다")
  void 메모가_없어도_번호가_나온다() throws Exception {
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);

    getDetail(김철수())
        .andExpect(jsonPath("$.data.watchId").value(watchId))
        .andExpect(jsonPath("$.data.memo").value(nullValue()));
  }

  @Test
  @DisplayName("[3] 찜하지 않은 공고면 watchId는 null이고 키는 있다")
  void 찜하지_않았으면_null이다() throws Exception {
    getDetail(김철수())
        .andExpect(jsonPath("$.data").value(hasKey("watchId")))
        .andExpect(jsonPath("$.data.watchId").value(nullValue()))
        .andExpect(jsonPath("$.data.watched").value(false));
  }

  @Test
  @DisplayName("[4] 다른 회사만 찜한 공고면 watchId는 null이다 (남의 찜 번호가 나가지 않는다)")
  void 다른_회사만_찜했으면_null이다() throws Exception {
    insertBidWatch(COMPANY_B, MAIN, PARK);

    getDetail(김철수())
        .andExpect(jsonPath("$.data").value(hasKey("watchId")))
        .andExpect(jsonPath("$.data.watchId").value(nullValue()));
  }

  @Test
  @DisplayName("[5] 포기한 찜도 번호가 나온다")
  void 포기한_찜도_번호가_나온다() throws Exception {
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM, "NOTICE", "2026-12-01 10:00:00", null);

    getDetail(김철수())
        .andExpect(jsonPath("$.data.watchId").value(watchId))
        .andExpect(jsonPath("$.data.watched").value(true));
  }

  @Test
  @DisplayName("[6] 비로그인이면 찜한 공고도 watchId는 null이고 찜을 조회하지 않는다")
  void 비로그인이면_null이고_조회하지_않는다() throws Exception {
    insertBidWatch(COMPANY_A, MAIN, KIM);

    getDetail(null)
        .andExpect(jsonPath("$.data").value(hasKey("watchId")))
        .andExpect(jsonPath("$.data.watchId").value(nullValue()));

    verifyNoInteractions(watchMapper);
  }
}
