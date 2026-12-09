package com.ssafy.bidalarm.watch.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FR-WATCH-03.9 찜 목록 서버 거르기·탭 건수 (케이스 1~10). 고정 시계는 베이스의 {@code NOW}(KST 10:00)이고, 마감 날짜는 그 시각
 * 기준이다.
 *
 * <p>기본 시드 7건: 진행 중 공고 2(bid2 12/05, bid1 12/10) · 마감 지난 공고 1(bid3) · 포기 + 마감 지난 공고 1(bid4) · 취소 +
 * 마감 지난 공고 1(bid5) · 마감 없는 진행 중 사전규격 1(spec1) · 포기 사전규격 1(spec2). 기대 건수 {전체 7, 진행 3, 마감 1, 포기·취소
 * 3}.
 */
class WatchListFilterTest extends WatchApiTestBase {

  private static String bid(int n) {
    return sortBidNo(n);
  }

  private static String spec(int n) {
    return listPreSpecNo(n);
  }

  private void seedDefault() {
    insertSortBidWatch(1, "2026-12-10 10:00:00");
    insertSortBidWatch(2, "2026-12-05 10:00:00");
    insertSortBidWatch(3, "2026-12-01 10:00:00");
    insertSortBid(4, "ACTIVE", "2026-12-01 10:00:00");
    insertBidWatch(COMPANY_A, bid(4), KIM, "NOTICE", "2026-12-01 14:30:00", null);
    insertSortBid(5, "CANCELED", "2026-12-02 10:00:00");
    insertBidWatch(COMPANY_A, bid(5), KIM);
    insertPreSpec(spec(1), null, null);
    insertPreSpecWatch(COMPANY_A, spec(1), KIM);
    insertPreSpec(spec(2), null, null);
    long gaveUp = insertPreSpecWatch(COMPANY_A, spec(2), KIM);
    jdbc.update("UPDATE watch SET gave_up_at = '2026-12-01 14:30:00' WHERE id = ?", gaveUp);
  }

  private ResultActions list(String queryString) throws Exception {
    MockHttpServletRequestBuilder request =
        get(java.net.URI.create("/api/watches" + (queryString.isEmpty() ? "" : "?" + queryString)));
    request.header("Authorization", 김철수());
    return mockMvc.perform(request);
  }

  private List<String> itemNos(ResultActions result) throws Exception {
    JsonNode items =
        objectMapper
            .readTree(result.andReturn().getResponse().getContentAsString())
            .path("data")
            .path("items");
    List<String> nos = new ArrayList<>();
    items.forEach(
        item ->
            nos.add(
                item.path("bid").isNull()
                    ? item.path("preSpec").path("preSpecNo").asText()
                    : item.path("bid").path("bidNoticeNo").asText()));
    return nos;
  }

  private ResultActions 건수는(ResultActions r, int all, int active, int closed, int stopped)
      throws Exception {
    return r.andExpect(jsonPath("$.data.counts.all").value(all))
        .andExpect(jsonPath("$.data.counts.active").value(active))
        .andExpect(jsonPath("$.data.counts.closed").value(closed))
        .andExpect(jsonPath("$.data.counts.stopped").value(stopped));
  }

  // 1
  @Test
  @DisplayName("[1] 거르기 없이 부르면 7건, totalCount 7, counts {7,3,1,3}")
  void 거르기_없으면_전체와_탭_건수를_준다() throws Exception {
    // Given
    seedDefault();

    // When
    ResultActions result = list("");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(7)))
        .andExpect(jsonPath("$.data.totalCount").value(7));
    건수는(result, 7, 3, 1, 3);
  }

  // 2
  @Test
  @DisplayName("[2] status=ACTIVE는 3건이고 마감 없는 사전규격이 맨 뒤이며 counts는 그대로다")
  void 진행_중_탭은_세_건이고_마감_없음이_맨_뒤다() throws Exception {
    // Given
    seedDefault();

    // When
    ResultActions result = list("status=ACTIVE");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(3)))
        .andExpect(jsonPath("$.data.totalCount").value(3));
    건수는(result, 7, 3, 1, 3);
    assertThat(itemNos(result)).containsExactly(bid(2), bid(1), spec(1));
  }

  @Test
  @DisplayName("[2] status=CLOSED는 1건이고 counts는 그대로다")
  void 마감_지남_탭은_한_건이다() throws Exception {
    // Given
    seedDefault();

    // When
    ResultActions result = list("status=CLOSED");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.totalCount").value(1));
    건수는(result, 7, 3, 1, 3);
    assertThat(itemNos(result)).containsExactly(bid(3));
  }

  @Test
  @DisplayName("[2] status=STOPPED는 포기·취소 3건이고 counts는 그대로다")
  void 포기_취소_탭은_세_건이다() throws Exception {
    // Given
    seedDefault();

    // When
    ResultActions result = list("status=STOPPED");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(3)))
        .andExpect(jsonPath("$.data.totalCount").value(3));
    건수는(result, 7, 3, 1, 3);
    assertThat(itemNos(result)).containsExactly(bid(5), bid(4), spec(2));
  }

  // 3
  @Test
  @DisplayName("[3] 마감 10:00:00인 공고·사전규격은 ACTIVE에만 나온다")
  void 마감_정각은_진행_중이다() throws Exception {
    // Given 공고·사전규격 각각 정각 마감과 1초 지난 마감
    insertSortBidWatch(1, "2026-12-03 10:00:00");
    insertSortBidWatch(2, "2026-12-03 09:59:59");
    insertPreSpec(spec(1), "2026-12-03 10:00:00", null);
    insertPreSpecWatch(COMPANY_A, spec(1), KIM);
    insertPreSpec(spec(2), "2026-12-03 09:59:59", null);
    insertPreSpecWatch(COMPANY_A, spec(2), KIM);

    // When
    ResultActions result = list("status=ACTIVE");

    // Then
    result.andExpect(status().isOk());
    assertThat(itemNos(result)).containsExactlyInAnyOrder(bid(1), spec(1));
  }

  @Test
  @DisplayName("[3] 마감 09:59:59인 공고·사전규격은 CLOSED에만 나온다")
  void 마감_1초_지났으면_마감_지남이다() throws Exception {
    // Given
    insertSortBidWatch(1, "2026-12-03 10:00:00");
    insertSortBidWatch(2, "2026-12-03 09:59:59");
    insertPreSpec(spec(1), "2026-12-03 10:00:00", null);
    insertPreSpecWatch(COMPANY_A, spec(1), KIM);
    insertPreSpec(spec(2), "2026-12-03 09:59:59", null);
    insertPreSpecWatch(COMPANY_A, spec(2), KIM);

    // When
    ResultActions result = list("status=CLOSED");

    // Then
    result.andExpect(status().isOk());
    assertThat(itemNos(result)).containsExactlyInAnyOrder(bid(2), spec(2));
  }

  // 4
  @Test
  @DisplayName("[4] 포기 + 취소 공고, 취소 + 마감 전 공고는 STOPPED에만 한 번씩 나오고 counts.stopped는 2다")
  void 포기와_취소가_겹쳐도_포기_취소_탭에_한_번만_센다() throws Exception {
    // Given 포기+취소 공고, 취소 + 마감 전 공고
    insertSortBid(1, "CANCELED", "2026-12-10 10:00:00");
    insertBidWatch(COMPANY_A, bid(1), KIM, "NOTICE", "2026-12-01 14:30:00", null);
    insertSortBid(2, "CANCELED", "2026-12-11 10:00:00");
    insertBidWatch(COMPANY_A, bid(2), KIM);

    // When
    ResultActions result = list("status=STOPPED");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(2)))
        .andExpect(jsonPath("$.data.totalCount").value(2));
    건수는(result, 2, 0, 0, 2);
    assertThat(itemNos(result)).containsExactlyInAnyOrder(bid(1), bid(2));
  }

  @Test
  @DisplayName("[4] 이전 차수만 취소된 공고는 ACTIVE다")
  void 이전_차수만_취소됐으면_진행_중이다() throws Exception {
    // Given 차수 000 취소, 최신 차수 001 정상
    insertExtraBid("000", "CANCELED", "2026-12-10 10:00:00");
    insertExtraBid("001", "ACTIVE", "2026-12-10 10:00:00");
    insertBidWatch(COMPANY_A, EXTRA, KIM);

    // When
    ResultActions result = list("status=ACTIVE");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.totalCount").value(1));
    건수는(result, 1, 1, 0, 0);
    assertThat(itemNos(result)).containsExactly(EXTRA);
  }

  // 5
  @Test
  @DisplayName("[5] type=BID는 5건이고 counts는 {5,2,1,2}다")
  void 공고만_보면_다섯_건과_그_건수다() throws Exception {
    // Given
    seedDefault();

    // When
    ResultActions result = list("type=BID");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(5)))
        .andExpect(jsonPath("$.data.totalCount").value(5));
    건수는(result, 5, 2, 1, 2);
  }

  @Test
  @DisplayName("[5] type=PRE_SPEC은 2건이고 counts는 {2,1,0,1}이다")
  void 사전규격만_보면_두_건과_그_건수다() throws Exception {
    // Given
    seedDefault();

    // When
    ResultActions result = list("type=PRE_SPEC");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(2)))
        .andExpect(jsonPath("$.data.totalCount").value(2));
    건수는(result, 2, 1, 0, 1);
  }

  // 6
  @Test
  @DisplayName("[6] type=BID&status=STOPPED는 2건이다")
  void 공고와_포기_취소를_함께_걸면_두_건이다() throws Exception {
    // Given
    seedDefault();

    // When
    ResultActions result = list("type=BID&status=STOPPED");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(2)))
        .andExpect(jsonPath("$.data.totalCount").value(2));
    assertThat(itemNos(result)).containsExactly(bid(5), bid(4));
  }

  @Test
  @DisplayName("[6] type=PRE_SPEC&status=CLOSED는 200이고 items가 비고 totalCount 0이다")
  void 맞는_것이_없으면_빈_목록이다() throws Exception {
    // Given
    seedDefault();

    // When
    ResultActions result = list("type=PRE_SPEC&status=CLOSED");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(0)))
        .andExpect(jsonPath("$.data.totalCount").value(0));
  }

  // 7
  @Test
  @DisplayName("[7] 찜이 하나도 없으면 counts는 null이 아니라 모두 0이다")
  void 찜이_없으면_건수가_모두_영이다() throws Exception {
    // Given 찜 없음

    // When
    ResultActions result = list("");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.counts", notNullValue()))
        .andExpect(jsonPath("$.data.totalCount").value(0));
    건수는(result, 0, 0, 0, 0);
  }

  // 8
  @Test
  @DisplayName("[8] status=STOPPED&size=2로 나누면 2건 + 1건이고 이어 붙이면 STOPPED 전체 순서다")
  void 거른_목록도_쪽을_나누면_순서가_이어진다() throws Exception {
    // Given
    seedDefault();

    // When
    ResultActions page1 = list("status=STOPPED&size=2&page=1");
    ResultActions page2 = list("status=STOPPED&size=2&page=2");

    // Then
    page1
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(2)))
        .andExpect(jsonPath("$.data.totalCount").value(3));
    page2
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.totalCount").value(3));
    List<String> joined = new ArrayList<>(itemNos(page1));
    joined.addAll(itemNos(page2));
    assertThat(joined).containsExactly(bid(5), bid(4), spec(2));
  }

  @Test
  @DisplayName("[8] 쪽을 넘기면(page=99, page=2147483647) items가 비고 totalCount 3과 counts는 그대로다")
  void 넘긴_쪽은_빈_목록이고_건수는_그대로다() throws Exception {
    // Given
    seedDefault();

    // When
    ResultActions far = list("status=STOPPED&size=2&page=99");
    ResultActions huge = list("status=STOPPED&size=2&page=2147483647");

    // Then
    for (ResultActions result : List.of(far, huge)) {
      result
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.data.items", hasSize(0)))
          .andExpect(jsonPath("$.data.totalCount").value(3));
      건수는(result, 7, 3, 1, 3);
    }
  }

  // 9
  @Test
  @DisplayName("[9] status=active(소문자)는 400 INVALID_INPUT이다")
  void 소문자_status는_400이다() throws Exception {
    seedDefault();

    list("status=active")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  @Test
  @DisplayName("[9] status를 두 번 주면(ACTIVE, CLOSED) 400 INVALID_INPUT이다")
  void status를_두_번_주면_400이다() throws Exception {
    seedDefault();

    mockMvc
        .perform(
            get("/api/watches").param("status", "ACTIVE", "CLOSED").header("Authorization", 김철수()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  @Test
  @DisplayName("[9] type=ALL은 400 INVALID_INPUT이다")
  void 모르는_type은_400이다() throws Exception {
    seedDefault();

    list("type=ALL")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  @Test
  @DisplayName("[9] status=&type= 빈 값은 거르지 않고 전체 7건이다")
  void 빈_값은_전체를_준다() throws Exception {
    seedDefault();

    list("status=&type=")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(7)))
        .andExpect(jsonPath("$.data.totalCount").value(7));
  }

  // 10
  @Test
  @DisplayName("[10] 다른 회사 찜과 공고 행 없는 찜은 items·totalCount·counts에 없다")
  void 남의_찜과_공고_행_없는_찜은_세지_않는다() throws Exception {
    // Given 기본 시드 + 다른 회사가 찜한 공고 + 공고 행 없는 찜
    seedDefault();
    insertBidWatch(COMPANY_B, bid(1), PARK);
    insertBidWithoutNotice();
    insertBidWatch(COMPANY_A, NO_NOTICE, KIM);

    // When
    ResultActions result = list("status=ACTIVE&type=BID");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(2)))
        .andExpect(jsonPath("$.data.totalCount").value(2));
    건수는(result, 5, 2, 1, 2);
    assertThat(itemNos(result)).containsExactly(bid(2), bid(1));
  }
}
