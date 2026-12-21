package com.ssafy.bidalarm.prespec.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.ssafy.bidalarm.watch.controller.WatchApiTestBase;
import com.ssafy.bidalarm.watch.mapper.WatchMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** FR-BID-02.36 케이스 8: 검색 카드의 watched (H2·실제 서비스·보안). */
class PreSpecSearchWatchedTest extends WatchApiTestBase {

  /** A: 우리 회사 찜, B: 다른 회사만 찜, C: 찜 없음. */
  private static final String A = listPreSpecNo(1);

  private static final String B = listPreSpecNo(2);
  private static final String C = listPreSpecNo(3);

  /** 시계 고정 2026-12-03 10:00 KST보다 뒤라 기본 검색에 나온다. */
  private static final String OPEN = "2026-12-20 10:00:00";

  @MockitoSpyBean WatchMapper watchMapper;

  private void 사전규격_셋_준비() {
    insertPreSpec(A, OPEN, null);
    insertPreSpec(B, OPEN, null);
    insertPreSpec(C, OPEN, null);
    insertPreSpecWatch(COMPANY_A, A, KIM);
    insertPreSpecWatch(COMPANY_B, B, PARK);
  }

  private ResultActions 검색(String authorization) throws Exception {
    MockHttpServletRequestBuilder request = get("/api/pre-specs");
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    return mockMvc.perform(request);
  }

  private Map<String, Boolean> watchedByNo(ResultActions result) throws Exception {
    JsonNode body = objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    Map<String, Boolean> watched = new LinkedHashMap<>();
    body.path("data")
        .path("items")
        .forEach(i -> watched.put(i.path("preSpecNo").asText(), i.path("watched").asBoolean()));
    return watched;
  }

  @Test
  void 비로그인이면_모든_줄이_watched_false이다() throws Exception {
    사전규격_셋_준비();

    ResultActions result = 검색(null).andExpect(status().isOk());

    assertThat(watchedByNo(result))
        .containsEntry(A, false)
        .containsEntry(B, false)
        .containsEntry(C, false);
  }

  @Test
  void 비로그인이면_찜_조회를_하지_않는다() throws Exception {
    사전규격_셋_준비();

    검색(null).andExpect(status().isOk());

    verify(watchMapper, never()).findWatchedPreSpecNos(anyLong(), anyCollection());
  }

  @Test
  void 로그인하면_우리_회사가_찜한_번호만_true이고_다른_회사만_찜한_번호는_false이다() throws Exception {
    사전규격_셋_준비();

    ResultActions result = 검색(김철수()).andExpect(status().isOk());

    assertThat(watchedByNo(result))
        .containsEntry(A, true)
        .containsEntry(B, false)
        .containsEntry(C, false);
  }

  @Test
  void 로그인한_검색은_찜_조회를_한_번만_한다() throws Exception {
    사전규격_셋_준비();

    검색(김철수()).andExpect(status().isOk());

    verify(watchMapper, times(1)).findWatchedPreSpecNos(anyLong(), anyCollection());
  }
}
