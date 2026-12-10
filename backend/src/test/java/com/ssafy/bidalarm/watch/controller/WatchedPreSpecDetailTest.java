package com.ssafy.bidalarm.watch.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import org.junit.jupiter.api.Test;

/** FR-PRESPEC-01.6 케이스 7: 전체 흐름(H2·실제 서비스·보안). */
class WatchedPreSpecDetailTest extends WatchApiTestBase {

  @Test
  void 토큰을_붙여_소문자_공백_번호로_불러도_DB_번호로_찜을_찾아_watched_true이다() throws Exception {
    insertPreSpecWatch(COMPANY_A, PRE_SPEC, LEE, "제안서 준비");

    mockMvc
        .perform(
            get(URI.create("/api/pre-specs/%20" + PRE_SPEC.toLowerCase() + "%20"))
                .header("Authorization", 김철수()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.preSpecNo").value(PRE_SPEC))
        .andExpect(jsonPath("$.data.watched").value(true))
        .andExpect(jsonPath("$.data.memo").value("제안서 준비"));
  }
}
