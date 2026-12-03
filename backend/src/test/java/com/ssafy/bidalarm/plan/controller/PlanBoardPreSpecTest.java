package com.ssafy.bidalarm.plan.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.ssafy.bidalarm.watch.controller.WatchApiTestBase;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-PLAN-01.3 보드에 사전규격 찜 포함 {@code GET /api/plans} (케이스 1~5). 시계는 UTC 영역의 {@code
 * 2026-12-03T01:00:00Z}, 곧 KST 2026-12-03 10:00:00이다.
 */
class PlanBoardPreSpecTest extends WatchApiTestBase {

  /** 07 「보드」 PlanCard의 12개 필드 (이 이름들만 있어야 한다). */
  private static final Set<String> CARD_FIELDS =
      Set.of(
          "watchId",
          "stage",
          "targetType",
          "bidNoticeNo",
          "preSpecNo",
          "title",
          "demandAgencyName",
          "closeAt",
          "closed",
          "canceled",
          "checklistDone",
          "checklistTotal");

  private ResultActions getPlans() throws Exception {
    return mockMvc.perform(get("/api/plans").header("Authorization", 김철수()));
  }

  private JsonNode items(ResultActions result) throws Exception {
    return objectMapper
        .readTree(result.andReturn().getResponse().getContentAsString())
        .path("data")
        .path("items");
  }

  private List<Long> itemWatchIds(ResultActions result) throws Exception {
    List<Long> ids = new ArrayList<>();
    items(result).forEach(item -> ids.add(item.path("watchId").asLong()));
    return ids;
  }

  private static String itemOf(long watchId) {
    return "$.data.items[?(@.watchId == %d)]".formatted(watchId);
  }

  /** 사전규격 n번(마감 closeAt, null이면 없음)을 넣고 김철수 회사(9001)가 찜한 행의 watch.id를 돌려준다. */
  private long insertPreSpecAndWatch(int n, String closeAt) {
    insertPreSpec(listPreSpecNo(n), closeAt, null);
    return insertPreSpecWatch(COMPANY_A, listPreSpecNo(n), KIM);
  }

  // 1
  @Test
  @DisplayName("[1] 의견 마감과 수요기관이 있는 사전규격 찜은 PRE_SPEC 카드 12개 필드로 나오고 체크리스트는 1/4다")
  void 사전규격_찜은_사전규격_카드로_나온다() throws Exception {
    // Given 의견 마감 12/10 18:00, 수요기관이 있는 사전규격 찜, 항목 4개 중 1개 완료
    String preSpecNo = listPreSpecNo(1);
    insertPreSpec(preSpecNo, "2026-12-10 18:00:00", null);
    jdbc.update(
        "UPDATE pre_spec SET title = ?, demand_agency_name = ? WHERE pre_spec_no = ?",
        "스마트 사업명",
        "한국수요기관",
        preSpecNo);
    long watchId = insertPreSpecWatch(COMPANY_A, preSpecNo, KIM);
    for (int i = 1; i <= 4; i++) {
      insertChecklistItem(watchId, "항목 " + i, i);
    }
    jdbc.update(
        "UPDATE plan_checklist_item SET done = TRUE WHERE watch_id = ? AND sort_order = 1",
        watchId);

    // When
    ResultActions result = getPlans();

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.items", hasSize(1)));
    assertThat(items(result).get(0).fieldNames())
        .toIterable()
        .containsExactlyInAnyOrderElementsOf(CARD_FIELDS);
    result
        .andExpect(jsonPath("$.data.items[0].watchId").value(watchId))
        .andExpect(jsonPath("$.data.items[0].stage").value("PRE_SPEC"))
        .andExpect(jsonPath("$.data.items[0].targetType").value("PRE_SPEC"))
        .andExpect(jsonPath("$.data.items[0].preSpecNo").value(preSpecNo))
        .andExpect(jsonPath("$.data.items[0].bidNoticeNo").value(nullValue()))
        .andExpect(jsonPath("$.data.items[0].title").value("스마트 사업명"))
        .andExpect(jsonPath("$.data.items[0].demandAgencyName").value("한국수요기관"))
        .andExpect(jsonPath("$.data.items[0].closeAt").value("2026-12-10T18:00:00+09:00"))
        .andExpect(jsonPath("$.data.items[0].closed").value(false))
        .andExpect(jsonPath("$.data.items[0].canceled").value(false))
        .andExpect(jsonPath("$.data.items[0].checklistDone").value(1))
        .andExpect(jsonPath("$.data.items[0].checklistTotal").value(4));
  }

  // 2
  @Test
  @DisplayName(
      "[2] 의견 마감이 09:59:59·10:00:00·10:00:01·없음이면 closed는 true·false·false·false이고 없음은 closeAt이 null이다")
  void 의견_마감_경계에서_closed가_갈린다() throws Exception {
    // Given 의견 마감 KST 09:59:59 / 10:00:00(정각) / 10:00:01 / 없음
    long before = insertPreSpecAndWatch(1, "2026-12-03 09:59:59");
    long exact = insertPreSpecAndWatch(2, "2026-12-03 10:00:00");
    long after = insertPreSpecAndWatch(3, "2026-12-03 10:00:01");
    long none = insertPreSpecAndWatch(4, null);

    // When
    ResultActions result = getPlans();

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.items", hasSize(4)));
    result
        .andExpect(jsonPath(itemOf(before) + ".closed", contains(true)))
        .andExpect(jsonPath(itemOf(exact) + ".closed", contains(false)))
        .andExpect(jsonPath(itemOf(after) + ".closed", contains(false)))
        .andExpect(jsonPath(itemOf(none) + ".closed", contains(false)))
        .andExpect(jsonPath(itemOf(none) + ".closeAt", contains(nullValue())));
  }

  // 3
  @Test
  @DisplayName("[3] 공고 찜과 사전규격 찜이 섞여도 마감 전 빠른 순 → 지난 것 최근 순 → 마감 없음, 같은 마감은 watchId 큰 것 먼저다")
  void 공고와_사전규격이_섞여도_같은_규칙으로_정렬된다() throws Exception {
    // Given 종류를 섞고, 기대 순서와 다르게 넣는다 (같은 마감 +3일 한 쌍은 공고가 먼저 들어가 id가 작다)
    long preNone = insertPreSpecAndWatch(1, null);
    long bidPast2 = insertSortBidWatch(1, "2026-12-01 10:00:00");
    long pairBid = insertSortBidWatch(2, "2026-12-06 10:00:00");
    long preFuture5 = insertPreSpecAndWatch(2, "2026-12-08 10:00:00");
    long bidFuture4 = insertSortBidWatch(3, "2026-12-07 10:00:00");
    long prePast1 = insertPreSpecAndWatch(3, "2026-12-02 10:00:00");
    long pairPre = insertPreSpecAndWatch(4, "2026-12-06 10:00:00");
    long preFuture2 = insertPreSpecAndWatch(5, "2026-12-05 10:00:00");
    long bidFuture1 = insertSortBidWatch(4, "2026-12-04 10:00:00");
    assertThat(pairPre).isGreaterThan(pairBid);

    // When
    ResultActions result = getPlans();

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.items", hasSize(9)));
    assertThat(itemWatchIds(result))
        .containsExactly(
            bidFuture1,
            preFuture2,
            pairPre,
            pairBid,
            bidFuture4,
            preFuture5,
            prePast1,
            bidPast2,
            preNone);
  }

  // 4
  @Test
  @DisplayName("[4] 포기한 사전규격 찜과 다른 회사의 사전규격 찜은 안 나오고, 포기를 되돌리면 다시 나온다")
  void 포기한_찜과_다른_회사_찜은_빠지고_되돌리면_나온다() throws Exception {
    // Given 정상 찜 하나, 포기한 찜 하나, 다른 회사(9002)의 찜 하나
    long normal = insertPreSpecAndWatch(1, "2026-12-10 18:00:00");
    long gaveUp = insertPreSpecAndWatch(2, "2026-12-11 18:00:00");
    jdbc.update("UPDATE watch SET gave_up_at = '2026-12-02 09:00:00' WHERE id = ?", gaveUp);
    insertPreSpec(listPreSpecNo(3), "2026-12-12 18:00:00", null);
    long other = insertPreSpecWatch(COMPANY_B, listPreSpecNo(3), PARK);

    // When
    ResultActions result = getPlans();

    // Then 정상 찜만
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.items", hasSize(1)));
    assertThat(itemWatchIds(result)).containsExactly(normal).doesNotContain(gaveUp, other);

    // And 포기를 되돌리면 다시 나온다
    jdbc.update("UPDATE watch SET gave_up_at = NULL WHERE id = ?", gaveUp);
    assertThat(itemWatchIds(getPlans())).containsExactly(normal, gaveUp);
  }

  // 5
  @Test
  @DisplayName("[5] PREP로 옮겨 둔 사전규격 찜은 stage PREP이고 targetType은 PRE_SPEC 그대로다")
  void 옮겨진_사전규격_찜은_칸만_바뀌고_종류는_그대로다() throws Exception {
    // Given
    long watchId = insertPreSpecAndWatch(1, "2026-12-10 18:00:00");
    jdbc.update("UPDATE watch SET status = 'PREP' WHERE id = ?", watchId);

    // When
    ResultActions result = getPlans();

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.items[0].watchId").value(watchId))
        .andExpect(jsonPath("$.data.items[0].stage").value("PREP"))
        .andExpect(jsonPath("$.data.items[0].targetType").value("PRE_SPEC"));
  }
}
