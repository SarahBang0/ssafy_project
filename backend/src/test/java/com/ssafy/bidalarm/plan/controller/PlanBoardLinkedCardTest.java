package com.ssafy.bidalarm.plan.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.watch.controller.WatchApiTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-DATA-10.4 케이스 5. 보드에서 공고·사전규격 두 칸이 모두 채워진 찜(연결 행, NOTICE)은 공고 카드 한 장으로만 나오고 사전규격 칸에는 사전규격만 찜한
 * 행만 있다. 고정 시계 2026-12-03 10:00 KST.
 */
class PlanBoardLinkedCardTest extends WatchApiTestBase {

  // 5
  @Test
  @DisplayName("[5] 연결 행은 보드에 공고 카드 한 장(두 번호 모두, 공고 값)이고 사전규격 칸에는 사전규격만 찜한 행 하나만 있다")
  void 연결된_찜은_보드에서_공고_카드_한_장이다() throws Exception {
    // Given 연결 행(NOTICE) 하나 + 사전규격만 찜한 행(PRE_SPEC) 하나
    insertSortBid(1, "ACTIVE", "2026-12-20 10:00:00");
    jdbc.update("UPDATE bid_notice SET title = '공고 제목' WHERE bid_no = ?", sortBidNo(1));
    insertPreSpec(listPreSpecNo(1), "2026-12-05 10:00:00", sortBidNo(1));
    jdbc.update(
        "INSERT INTO watch (company_id, bid_no, pre_spec_no, status, created_by, updated_by,"
            + " created_at, updated_at) VALUES (?, ?, ?, 'NOTICE', ?, ?, '2026-11-30 09:00:00',"
            + " '2026-11-30 09:00:00')",
        COMPANY_A,
        sortBidNo(1),
        listPreSpecNo(1),
        KIM,
        KIM);
    long linked =
        jdbc.queryForObject(
            "SELECT id FROM watch WHERE company_id = ? AND bid_no = ?",
            Long.class,
            COMPANY_A,
            sortBidNo(1));
    insertPreSpec(listPreSpecNo(2), "2026-12-06 10:00:00", null);
    long specOnly = insertPreSpecWatch(COMPANY_A, listPreSpecNo(2), KIM);

    // When
    ResultActions result = mockMvc.perform(get("/api/plans").header("Authorization", 김철수()));

    // Then 카드는 모두 2장, 연결 행은 공고 카드 한 장
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.items", hasSize(2)));
    String linkedCard = "$.data.items[?(@.watchId == %d)]".formatted(linked);
    result
        .andExpect(jsonPath(linkedCard + ".stage").value(org.hamcrest.Matchers.contains("NOTICE")))
        .andExpect(
            jsonPath(linkedCard + ".targetType").value(org.hamcrest.Matchers.contains("BID")))
        .andExpect(
            jsonPath(linkedCard + ".bidNoticeNo")
                .value(org.hamcrest.Matchers.contains(sortBidNo(1))))
        .andExpect(
            jsonPath(linkedCard + ".preSpecNo")
                .value(org.hamcrest.Matchers.contains(listPreSpecNo(1))))
        .andExpect(jsonPath(linkedCard + ".title").value(org.hamcrest.Matchers.contains("공고 제목")))
        .andExpect(
            jsonPath(linkedCard + ".closeAt")
                .value(org.hamcrest.Matchers.contains("2026-12-20T10:00:00+09:00")));
    // And 사전규격 칸에는 사전규격만 찜한 행 하나
    String specColumn = "$.data.items[?(@.stage == 'PRE_SPEC')].watchId";
    result.andExpect(jsonPath(specColumn).value(org.hamcrest.Matchers.contains((int) specOnly)));
    assertThat(linked).isNotEqualTo(specOnly);
  }
}
