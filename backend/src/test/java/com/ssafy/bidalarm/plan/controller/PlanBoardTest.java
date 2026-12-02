package com.ssafy.bidalarm.plan.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.ssafy.bidalarm.plan.mapper.PlanBoardMapper;
import com.ssafy.bidalarm.watch.controller.WatchApiTestBase;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FR-PLAN-01.1 보드 조회 뼈대 {@code GET /api/plans}. 공고 찜만, 회사 단위, 포기 제외, 최신 차수 카드, 체크리스트 집계 한 번, 데이터 이상
 * 걸러내기 (케이스 1~10). 사전규격 찜은 01.3이 채운다. 2·9번은 01.2(케이스 7)에서 마감순 정렬·closed·canceled 규칙으로 바꿨고, 경계는
 * {@link PlanBoardSortTest}가 확인한다.
 */
@ExtendWith(OutputCaptureExtension.class)
class PlanBoardTest extends WatchApiTestBase {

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

  @MockitoSpyBean PlanBoardMapper planBoardMapper;

  @BeforeEach
  void clearCollectLog() {
    jdbc.update("DELETE FROM collect_log");
  }

  @AfterEach
  void clearCollectLogAfter() {
    jdbc.update("DELETE FROM collect_log");
  }

  private void insertCollectLog(String jobType, String status, String rangeEnd) {
    jdbc.update(
        "INSERT INTO collect_log (job_type, range_start, range_end, status, started_at)"
            + " VALUES (?, '2026-12-01 00:00:00', ?, ?, ?)",
        jobType,
        rangeEnd,
        status,
        rangeEnd);
  }

  /** 보드 GET. authorization이 null이면 헤더 없음. */
  private ResultActions getPlans(String authorization) throws Exception {
    MockHttpServletRequestBuilder request = get("/api/plans");
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    return mockMvc.perform(request);
  }

  /** 찜에 체크리스트 항목 total개를 넣고, 앞의 done개를 완료로 바꾼다. */
  private void insertChecklist(long watchId, int total, int done) {
    for (int i = 1; i <= total; i++) {
      insertChecklistItem(watchId, "항목 " + i, i);
    }
    jdbc.update(
        "UPDATE plan_checklist_item SET done = TRUE WHERE watch_id = ? AND sort_order <= ?",
        watchId,
        done);
  }

  private JsonNode body(ResultActions result) throws Exception {
    return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
  }

  /** items의 watchId를 나온 순서대로 돌려준다. */
  private List<Long> itemWatchIds(ResultActions result) throws Exception {
    List<Long> ids = new ArrayList<>();
    body(result).path("data").path("items").forEach(item -> ids.add(item.path("watchId").asLong()));
    return ids;
  }

  private static String itemOf(long watchId) {
    return "$.data.items[?(@.watchId == %d)]".formatted(watchId);
  }

  // 1
  @Test
  @DisplayName("[1] 공고 찜 1개면 data는 items·collectedAt뿐이고 항목은 12개 필드, 최신 001 차수 값, 체크리스트 2/4다")
  void 공고_찜_하나면_보드_모양과_카드_필드를_준다() throws Exception {
    // Given 김철수 회사가 MAIN을 찜, 차수별 수요기관이 다르고 항목 4개 중 2개 완료
    jdbc.update(
        "UPDATE bid_notice SET demand_agency_name = '이전 수요기관' WHERE bid_no = ? AND bid_ord = '000'",
        MAIN);
    jdbc.update(
        "UPDATE bid_notice SET demand_agency_name = '최신 수요기관' WHERE bid_no = ? AND bid_ord = '001'",
        MAIN);
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    insertChecklist(watchId, 4, 2);

    // When
    ResultActions result = getPlans(김철수());

    // Then 200, data 키는 items·collectedAt만 (page·size·totalCount 없음)
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.items", hasSize(1)));
    JsonNode data = body(result).path("data");
    assertThat(data.fieldNames()).toIterable().containsExactlyInAnyOrder("items", "collectedAt");
    // And 항목은 07의 12개 필드만, 값은 최신 차수(001) 기준
    JsonNode card = data.path("items").get(0);
    assertThat(card.fieldNames()).toIterable().containsExactlyInAnyOrderElementsOf(CARD_FIELDS);
    result
        .andExpect(jsonPath("$.data.items[0].watchId").value(watchId))
        .andExpect(jsonPath("$.data.items[0].stage").value("NOTICE"))
        .andExpect(jsonPath("$.data.items[0].targetType").value("BID"))
        .andExpect(jsonPath("$.data.items[0].bidNoticeNo").value(MAIN))
        .andExpect(jsonPath("$.data.items[0].preSpecNo").value(nullValue()))
        .andExpect(jsonPath("$.data.items[0].title").value("제목 " + MAIN + "-001"))
        .andExpect(jsonPath("$.data.items[0].demandAgencyName").value("최신 수요기관"))
        .andExpect(jsonPath("$.data.items[0].closeAt").value("2026-12-21T10:00:00+09:00"))
        .andExpect(jsonPath("$.data.items[0].checklistDone").value(2))
        .andExpect(jsonPath("$.data.items[0].checklistTotal").value(4));
  }

  // 2
  @Test
  @DisplayName("[2] 같은 회사의 다른 회원 찜도 나오고 다른 회사 찜은 없다 (마감 전 → 마감 지난 순)")
  void 같은_회사_찜은_모두_나오고_다른_회사_찜은_없다() throws Exception {
    // Given 9001은 김철수·이영희가 각각 1, 9002는 박민수가 1
    long kimWatch = insertBidWatch(COMPANY_A, MAIN, KIM);
    long leeWatch = insertBidWatch(COMPANY_A, CLOSED, LEE);
    long parkWatch = insertBidWatch(COMPANY_B, CANCELED, PARK);

    // When
    ResultActions result = getPlans(김철수());

    // Then 9001의 2장만, 01.2 규칙으로 마감 전(MAIN) → 마감 지난(CLOSED) 순
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.items", hasSize(2)));
    assertThat(itemWatchIds(result)).containsExactly(kimWatch, leeWatch).doesNotContain(parkWatch);
  }

  // 3
  @Test
  @DisplayName("[3] 포기한 찜은 빠지고 gave_up_at을 NULL로 되돌리면 다시 나온다")
  void 포기한_찜은_빠지고_되돌리면_다시_나온다() throws Exception {
    // Given 포기한 찜과 정상 찜
    long gaveUp = insertBidWatch(COMPANY_A, CLOSED, KIM, "NOTICE", "2026-12-01 14:30:00", null);
    long normal = insertBidWatch(COMPANY_A, MAIN, KIM);

    // When / Then 포기한 찜은 없다
    ResultActions before = getPlans(김철수());
    before.andExpect(status().isOk()).andExpect(jsonPath("$.data.items", hasSize(1)));
    assertThat(itemWatchIds(before)).containsExactly(normal);

    // When 포기를 되돌린다
    jdbc.update("UPDATE watch SET gave_up_at = NULL WHERE id = ?", gaveUp);
    ResultActions after = getPlans(김철수());

    // Then 다시 나온다
    after.andExpect(status().isOk()).andExpect(jsonPath("$.data.items", hasSize(2)));
    assertThat(itemWatchIds(after)).containsExactly(normal, gaveUp);
  }

  // 4
  @Test
  @DisplayName("[4] PREP 단계 찜은 stage PREP이고, 수요기관명이 없는 공고는 demandAgencyName이 null이다")
  void 단계와_수요기관명_없음은_값_그대로이고_null이다() throws Exception {
    // Given PREP 단계 찜, MAIN 차수들에는 수요기관명을 넣지 않았다
    insertBidWatch(COMPANY_A, MAIN, KIM, "PREP", null, null);

    // When
    ResultActions result = getPlans(김철수());

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.items[0].stage").value("PREP"))
        .andExpect(jsonPath("$.data.items[0]", hasKey("demandAgencyName")))
        .andExpect(jsonPath("$.data.items[0].demandAgencyName").value(nullValue()));
  }

  // 5
  @Test
  @DisplayName("[5] 항목 0개·3개 중 1개·4개 중 4개는 0·0, 1·3, 4·4이고 보드 매퍼는 카드 수와 관계없이 한 번만 부른다")
  void 체크리스트_수는_찜별로_세고_보드_쿼리는_한_번이다() throws Exception {
    // Given 찜 3장: 항목 0개 / 3개 중 1개 완료 / 4개 중 4개 완료
    long none = insertBidWatch(COMPANY_A, MAIN, KIM);
    long some = insertBidWatch(COMPANY_A, CLOSED, KIM);
    long all = insertBidWatch(COMPANY_A, CANCELED, KIM);
    insertChecklist(some, 3, 1);
    insertChecklist(all, 4, 4);

    // When
    ResultActions result = getPlans(김철수());

    // Then 찜별 0·0, 1·3, 4·4
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(3)))
        .andExpect(jsonPath(itemOf(none) + ".checklistDone", contains(0)))
        .andExpect(jsonPath(itemOf(none) + ".checklistTotal", contains(0)))
        .andExpect(jsonPath(itemOf(some) + ".checklistDone", contains(1)))
        .andExpect(jsonPath(itemOf(some) + ".checklistTotal", contains(3)))
        .andExpect(jsonPath(itemOf(all) + ".checklistDone", contains(4)))
        .andExpect(jsonPath(itemOf(all) + ".checklistTotal", contains(4)));
    // And 보드 매퍼 메서드는 카드마다가 아니라 요청당 한 번
    // 01.2에서 매퍼가 기준 시각(now)도 받게 되어 인자를 맞췄다. 「요청당 한 번」은 그대로다.
    verify(planBoardMapper, times(1)).findBoard(anyLong(), any());
  }

  // 6
  @Test
  @DisplayName("[6] 찜이 없으면 200이고 items는 빈 배열, collectedAt 키는 있다")
  void 찜이_없으면_빈_보드다() throws Exception {
    // Given 김철수 회사에 찜 없음

    // When
    ResultActions result = getPlans(김철수());

    // Then 오류가 아니다
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.items", empty()))
        .andExpect(jsonPath("$.data", hasKey("collectedAt")));
  }

  // 7
  @Test
  @DisplayName("[7] 최신 차수 bid_notice가 없는 찜은 500 없이 그 카드만 빠지고 WARN에 watchId·bidNo를 남긴다")
  void 공고_행이_없는_찜은_빠지고_WARN_로그를_남긴다(CapturedOutput output) throws Exception {
    // Given bid 행만 있는 공고의 찜(데이터 이상) 1과 정상 찜 1
    insertBidWithoutNotice();
    long brokenId = insertBidWatch(COMPANY_A, NO_NOTICE, KIM);
    long okId = insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = getPlans(김철수());

    // Then 정상 카드만 나온다
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.items[0].watchId").value(okId))
        .andExpect(jsonPath("$.data.items[0].bidNoticeNo").value(MAIN));
    // And WARN 로그에 watchId·bidNo (같은 줄)
    assertThat(output.getAll().lines())
        .anyMatch(
            line ->
                line.contains("WARN")
                    && line.contains(String.valueOf(brokenId))
                    && line.contains(NO_NOTICE));
  }

  // 8
  @Test
  @DisplayName("[8] 성공 수집이 있으면 collectedAt은 마지막 성공 끝 시각 +09:00이다 (실패·사전규격 수집은 제외)")
  void 성공_수집이_있으면_collectedAt은_마지막_성공_끝이다() throws Exception {
    // Given BID 성공 08시·10시, 더 늦은 BID 실패 12시, PRE_SPEC 성공 13시
    insertCollectLog("BID", "SUCCESS", "2026-12-01 08:00:00");
    insertCollectLog("BID", "SUCCESS", "2026-12-01 10:00:00");
    insertCollectLog("BID", "FAILED", "2026-12-01 12:00:00");
    insertCollectLog("PRE_SPEC", "SUCCESS", "2026-12-01 13:00:00");
    insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = getPlans(김철수());

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.collectedAt").value("2026-12-01T10:00:00+09:00"))
        .andExpect(jsonPath("$.data.items", hasSize(1)));
  }

  @Test
  @DisplayName("[8] 성공 수집이 없으면 collectedAt은 null이고 나머지는 정상이다")
  void 성공_수집이_없으면_collectedAt은_null이고_나머지는_정상이다() throws Exception {
    // Given 수집 이력 없음, 찜 1
    insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = getPlans(김철수());

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data", hasKey("collectedAt")))
        .andExpect(jsonPath("$.data.collectedAt").value(nullValue()))
        .andExpect(jsonPath("$.data.items", hasSize(1)));
  }

  // 9
  @Test
  @DisplayName("[9] 사전규격 찜은 안 나오고(01.3 전), 마감 지난 공고 찜은 closed true, 취소 공고 찜은 canceled true다")
  void 사전규격은_빠지고_마감_지난_공고는_closed_취소_공고는_canceled다() throws Exception {
    // Given 사전규격 찜, 마감 지난 공고 찜, 취소 공고 찜
    long preSpecWatch = insertPreSpecWatch(COMPANY_A, PRE_SPEC, KIM);
    long closedWatch = insertBidWatch(COMPANY_A, CLOSED, KIM);
    long canceledWatch = insertBidWatch(COMPANY_A, CANCELED, KIM);

    // When
    ResultActions result = getPlans(김철수());

    // Then 공고 찜 2장만 (사전규격 제외). 01.2 규칙: 마감 지난 공고는 closed, 취소 공고는 canceled
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.items", hasSize(2)));
    assertThat(itemWatchIds(result))
        .containsExactlyInAnyOrder(closedWatch, canceledWatch)
        .doesNotContain(preSpecWatch);
    result
        .andExpect(jsonPath(itemOf(closedWatch) + ".closed", contains(true)))
        .andExpect(jsonPath(itemOf(closedWatch) + ".canceled", contains(false)))
        .andExpect(jsonPath(itemOf(canceledWatch) + ".closed", contains(false)))
        .andExpect(jsonPath(itemOf(canceledWatch) + ".canceled", contains(true)));
  }

  // 10 (회귀 보호: /api/** 기본 차단이라 구현 전에도 통과한다)
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[10] Access가 없거나 잘못되면 401 UNAUTHORIZED이다")
  @NullSource
  @ValueSource(strings = {"Bearer abc"})
  void 헤더가_없거나_잘못된_토큰이면_401이다(String authorization) throws Exception {
    // Given 9001 찜 한 개
    insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = getPlans(authorization);

    // Then
    result
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }
}
