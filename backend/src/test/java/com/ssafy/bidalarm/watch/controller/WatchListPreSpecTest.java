package com.ssafy.bidalarm.watch.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-WATCH-03.4 내 찜 목록에 사전규격 찜 포함. 고정 시계 2026-12-03 10:00 KST에서 항목 모양, 공고와 섞인 마감순 정렬·동률·경계, 쪽 나누기,
 * 회사 단위, 포기·본공고 연결 사전규격, 요청당 now 읽기를 확인한다 (케이스 1~9·11. 10은 03.1~03.3 기존 테스트를 그대로 돌려 확인하고, 12는 로컬
 * MySQL 확인이라 자동 테스트가 없다. 서비스 단위 11은 {@code WatchListServiceTest}). 공고는 {@code sortBidNo(n)}, 사전규격은
 * {@code listPreSpecNo(n)}이다. watch.id 순서가 우연히 정답과 같지 않게 넣는 순서를 정한다.
 */
class WatchListPreSpecTest extends WatchApiTestBase {

  /** 사전규격 n을 넣고 김철수 회사(9001)가 찜한 행의 watch.id를 돌려준다. opinionCloseAt이 null이면 마감 없음. */
  private long insertListPreSpecWatch(int n, String opinionCloseAt) {
    insertPreSpec(listPreSpecNo(n), opinionCloseAt, null);
    return insertPreSpecWatch(COMPANY_A, listPreSpecNo(n), KIM);
  }

  private static String bid(int n) {
    return sortBidNo(n);
  }

  private static String spec(int n) {
    return listPreSpecNo(n);
  }

  /** items를 나온 순서대로 공고는 공고번호, 사전규격은 사전규격번호로 돌려준다. */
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

  // 1
  @Test
  @DisplayName("[1] 사전규격 찜 1개면 항목이 PRE_SPEC 모양이고 preSpec 카드 8필드와 closeAt = 의견 마감이다")
  void 사전규격_찜_하나면_사전규격_항목_모양을_준다() throws Exception {
    // Given 모든 칼럼이 있는 사전규격을 메모와 함께 찜
    jdbc.update(
        "INSERT INTO pre_spec (pre_spec_no, title, demand_agency_name, budget_amount,"
            + " opinion_close_at, registered_at, spec_doc_url, raw_json, collected_at)"
            + " VALUES (?, '정보화 사전규격', '서울특별시', 150000000, '2026-12-10 18:00:00',"
            + " '2026-11-28 09:00:00', 'https://spec.example/R.pdf', '{}', '2026-11-28 10:00:00')",
        spec(1));
    long watchId = insertPreSpecWatch(COMPANY_A, spec(1), KIM, "검토 필요");

    // When
    ResultActions result = getWatches(김철수());

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.totalCount").value(1))
        .andExpect(jsonPath("$.data.items[0].watchId").value(watchId))
        .andExpect(jsonPath("$.data.items[0].targetType").value("PRE_SPEC"))
        .andExpect(jsonPath("$.data.items[0]", hasKey("bid")))
        .andExpect(jsonPath("$.data.items[0].bid").value(nullValue()))
        .andExpect(jsonPath("$.data.items[0].preSpec.preSpecNo").value(spec(1)))
        .andExpect(jsonPath("$.data.items[0].preSpec.title").value("정보화 사전규격"))
        .andExpect(jsonPath("$.data.items[0].preSpec.demandAgencyName").value("서울특별시"))
        .andExpect(jsonPath("$.data.items[0].preSpec.budgetAmount").value(150000000))
        .andExpect(
            jsonPath("$.data.items[0].preSpec.opinionCloseAt").value("2026-12-10T18:00:00+09:00"))
        .andExpect(
            jsonPath("$.data.items[0].preSpec.registeredAt").value("2026-11-28T09:00:00+09:00"))
        .andExpect(
            jsonPath("$.data.items[0].preSpec.attachmentUrl").value("https://spec.example/R.pdf"))
        .andExpect(jsonPath("$.data.items[0].preSpec.watched").value(true))
        .andExpect(jsonPath("$.data.items[0].memo").value("검토 필요"))
        .andExpect(jsonPath("$.data.items[0].stage").value("PRE_SPEC"))
        .andExpect(jsonPath("$.data.items[0]", hasKey("gaveUpAt")))
        .andExpect(jsonPath("$.data.items[0].gaveUpAt").value(nullValue()))
        .andExpect(jsonPath("$.data.items[0].closeAt").value("2026-12-10T18:00:00+09:00"))
        .andExpect(jsonPath("$.data.items[0].closed").value(false))
        .andExpect(jsonPath("$.data.items[0].canceled").value(false));
  }

  // 2
  @Test
  @DisplayName("[2] preSpec.attachmentUrl은 pre_spec.spec_doc_url 값 그대로다")
  void attachmentUrl은_spec_doc_url_값이다() throws Exception {
    // Given 사전규격서 URL이 있는 사전규격을 찜
    jdbc.update(
        "INSERT INTO pre_spec (pre_spec_no, title, opinion_close_at, spec_doc_url, raw_json,"
            + " collected_at) VALUES (?, '사전규격 제목', '2026-12-10 18:00:00',"
            + " 'https://spec.example/download?no=R26BD00000201&type=1', '{}',"
            + " '2026-11-28 10:00:00')",
        spec(1));
    insertPreSpecWatch(COMPANY_A, spec(1), KIM);

    // When
    ResultActions result = getWatches(김철수());

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(
            jsonPath("$.data.items[0].preSpec.attachmentUrl")
                .value("https://spec.example/download?no=R26BD00000201&type=1"));
  }

  // 3
  @Test
  @DisplayName("[3] 공고와 사전규격이 섞여도 마감 전 빠른 순 → 마감 지난 최근 순 → 마감 없음으로 한 줄 정렬된다")
  void 공고와_사전규격이_03_3_규칙으로_한_줄_정렬된다() throws Exception {
    // Given 넣는 순서는 정답과 다르게: 지난 공고(1)·마감 없는 사전규격(1)·공고(2) 12/04·사전규격(2) 12/03 17:00·
    // 지난 공고(3) 12/02·사전규격(3) 12/05
    insertSortBidWatch(1, "2026-12-01 10:00:00");
    insertListPreSpecWatch(1, null);
    insertSortBidWatch(2, "2026-12-04 10:00:00");
    insertListPreSpecWatch(2, "2026-12-03 17:00:00");
    insertSortBidWatch(3, "2026-12-02 10:00:00");
    insertListPreSpecWatch(3, "2026-12-05 10:00:00");

    // When
    ResultActions result = getWatches(김철수());

    // Then 마감 전(사전규격2 → 공고2 → 사전규격3), 마감 지남(공고3 → 공고1), 마감 없음(사전규격1)
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.totalCount").value(6));
    assertThat(itemNos(result)).containsExactly(spec(2), bid(2), spec(3), bid(3), bid(1), spec(1));
  }

  // 4
  @Test
  @DisplayName("[4] 공고와 사전규격의 마감이 같으면 나중에 찜한 사전규격이 먼저다")
  void 같은_마감이면_나중에_찜한_사전규격이_먼저다() throws Exception {
    // Given 공고를 먼저, 같은 마감의 사전규격을 나중에 찜
    insertSortBidWatch(1, "2026-12-05 10:00:00");
    insertListPreSpecWatch(1, "2026-12-05 10:00:00");

    // When
    ResultActions result = getWatches(김철수());

    // Then watch.id가 큰 사전규격이 먼저
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.items", hasSize(2)));
    assertThat(itemNos(result)).containsExactly(spec(1), bid(1));
  }

  @Test
  @DisplayName("[4] 공고와 사전규격의 마감이 같으면 나중에 찜한 공고가 먼저다")
  void 같은_마감이면_나중에_찜한_공고가_먼저다() throws Exception {
    // Given 사전규격을 먼저, 같은 마감의 공고를 나중에 찜
    insertListPreSpecWatch(1, "2026-12-05 10:00:00");
    insertSortBidWatch(1, "2026-12-05 10:00:00");

    // When
    ResultActions result = getWatches(김철수());

    // Then watch.id가 큰 공고가 먼저
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.items", hasSize(2)));
    assertThat(itemNos(result)).containsExactly(bid(1), spec(1));
  }

  // 5
  @Test
  @DisplayName("[5] 의견 마감 정각(10:00:00)은 closed false이고 마감 전 구역의 맨 앞이다")
  void 의견_마감_정각은_마감_전_구역의_맨_앞이다() throws Exception {
    // Given 사전규격 정각을 먼저, 1초 뒤 공고와 1초 앞 공고를 나중에 찜
    insertListPreSpecWatch(1, "2026-12-03 10:00:00");
    insertSortBidWatch(1, "2026-12-03 10:00:01");
    insertSortBidWatch(2, "2026-12-03 09:59:59");

    // When
    ResultActions result = getWatches(김철수());

    // Then 정각 사전규격 → 1초 뒤 공고 → (마감 지남) 1초 앞 공고
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items[0].targetType").value("PRE_SPEC"))
        .andExpect(jsonPath("$.data.items[0].closed").value(false));
    assertThat(itemNos(result)).containsExactly(spec(1), bid(1), bid(2));
  }

  @Test
  @DisplayName("[5] 의견 마감 1초 지난(09:59:59) 사전규격은 closed true이고 마감 지난 구역의 맨 앞이다")
  void 의견_마감_1초_지난_것은_마감_지난_구역의_맨_앞이다() throws Exception {
    // Given 사전규격 1초 지남을 먼저, 하루 전 공고와 마감 전 공고를 나중에 찜
    insertListPreSpecWatch(1, "2026-12-03 09:59:59");
    insertSortBidWatch(1, "2026-12-02 10:00:00");
    insertSortBidWatch(2, "2026-12-04 10:00:00");

    // When
    ResultActions result = getWatches(김철수());

    // Then 마감 전 공고2, 그 뒤 마감 지난 구역에서 사전규격이 맨 앞
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(3)))
        .andExpect(jsonPath("$.data.items[1].targetType").value("PRE_SPEC"))
        .andExpect(jsonPath("$.data.items[1].closed").value(true));
    assertThat(itemNos(result)).containsExactly(bid(2), spec(1), bid(1));
  }

  @Test
  @DisplayName("[5] 의견 마감이 null인 사전규격은 closed false이고 closeAt null이며 맨 뒤다")
  void 의견_마감_null이면_closed_false이고_맨_뒤다() throws Exception {
    // Given 마감 없는 사전규격을 가장 먼저, 마감 전·마감 지난 공고를 나중에 찜
    insertListPreSpecWatch(1, null);
    insertSortBidWatch(1, "2026-12-06 10:00:00");
    insertSortBidWatch(2, "2026-12-01 10:00:00");

    // When
    ResultActions result = getWatches(김철수());

    // Then 마감 전 공고1 → 마감 지난 공고2 → 마감 없음 사전규격
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(3)))
        .andExpect(jsonPath("$.data.items[2].targetType").value("PRE_SPEC"))
        .andExpect(jsonPath("$.data.items[2].closed").value(false))
        .andExpect(jsonPath("$.data.items[2]", hasKey("closeAt")))
        .andExpect(jsonPath("$.data.items[2].closeAt").value(nullValue()));
    assertThat(itemNos(result)).containsExactly(bid(1), bid(2), spec(1));
  }

  // 6
  @Test
  @DisplayName("[6] 공고 2 + 사전규격 2를 size=3으로 나누면 1쪽 3건·2쪽 1건, totalCount 4, 이어 붙이면 size=20 한 번과 같다")
  void 두_종류에_걸친_쪽도_건수와_순서가_맞다() throws Exception {
    // Given 공고·사전규격이 번갈아 걸치는 마감: 사전규격1 12/04, 공고1 12/05, 사전규격2 12/06, 공고2 12/07
    insertSortBidWatch(1, "2026-12-05 10:00:00");
    insertListPreSpecWatch(2, "2026-12-06 10:00:00");
    insertListPreSpecWatch(1, "2026-12-04 10:00:00");
    insertSortBidWatch(2, "2026-12-07 10:00:00");
    String authorization = 김철수();

    // When
    ResultActions page1 = getWatchesWithQuery(authorization, "page", "1", "size", "3");
    ResultActions page2 = getWatchesWithQuery(authorization, "page", "2", "size", "3");
    ResultActions all = getWatchesWithQuery(authorization, "size", "20");

    // Then
    page1
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(3)))
        .andExpect(jsonPath("$.data.totalCount").value(4));
    page2
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.totalCount").value(4));
    all.andExpect(jsonPath("$.data.items", hasSize(4)))
        .andExpect(jsonPath("$.data.totalCount").value(4));
    List<String> joined = new ArrayList<>(itemNos(page1));
    joined.addAll(itemNos(page2));
    assertThat(joined).containsExactly(spec(1), bid(1), spec(2), bid(2));
    assertThat(joined).isEqualTo(itemNos(all));
  }

  // 7
  @Test
  @DisplayName("[7] 다른 회사의 사전규격 찜은 목록에도 totalCount에도 없다")
  void 다른_회사의_사전규격_찜은_나오지_않는다() throws Exception {
    // Given 박민수 회사(9002)가 사전규격을 찜, 김철수 회사(9001)는 공고만 찜
    insertPreSpec(spec(1), "2026-12-10 18:00:00", null);
    insertPreSpecWatch(COMPANY_B, spec(1), PARK);
    insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = getWatches(김철수());

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.totalCount").value(1))
        .andExpect(jsonPath("$.data.items[0].targetType").value("BID"));
  }

  // 8
  @Test
  @DisplayName("[8] 포기한 사전규격 찜도 목록에 나오고 gaveUpAt이 +09:00 ISO 값이다")
  void 포기한_사전규격_찜도_나온다() throws Exception {
    // Given 사전규격 찜을 포기 처리
    long watchId = insertListPreSpecWatch(1, "2026-12-10 18:00:00");
    jdbc.update("UPDATE watch SET gave_up_at = '2026-12-01 14:30:00' WHERE id = ?", watchId);

    // When
    ResultActions result = getWatches(김철수());

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.totalCount").value(1))
        .andExpect(jsonPath("$.data.items[0].targetType").value("PRE_SPEC"))
        .andExpect(jsonPath("$.data.items[0].gaveUpAt").value("2026-12-01T14:30:00+09:00"));
  }

  // 9
  @Test
  @DisplayName("[9] 본공고가 연결된(bid_notice_nos 있음) 사전규격 찜도 사전규격 카드로 나온다")
  void 본공고_연결된_사전규격도_사전규격_카드로_나온다() throws Exception {
    // Given 본공고(MAIN)가 연결된 사전규격을 찜
    insertPreSpec(PRE_SPEC_LINKED, "2026-12-10 18:00:00", MAIN);
    insertPreSpecWatch(COMPANY_A, PRE_SPEC_LINKED, KIM);

    // When
    ResultActions result = getWatches(김철수());

    // Then 공고 카드로 합쳐지지 않는다
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.items[0].targetType").value("PRE_SPEC"))
        .andExpect(jsonPath("$.data.items[0].bid").value(nullValue()))
        .andExpect(jsonPath("$.data.items[0].preSpec.preSpecNo").value(PRE_SPEC_LINKED));
  }

  // 11
  @Test
  @DisplayName("[11] 공고·사전규격이 섞인 목록을 한 번 부르면 서비스가 Clock을 읽는 호출은 1번이다")
  void 공고와_사전규격_섞인_목록_한_번에_Clock을_한_번만_읽는다() throws Exception {
    // Given 공고 2 + 사전규격 2, 토큰 발급은 카운트에 들지 않는다
    insertSortBidWatch(1, "2026-12-05 10:00:00");
    insertSortBidWatch(2, "2026-12-01 10:00:00");
    insertListPreSpecWatch(1, "2026-12-06 10:00:00");
    insertListPreSpecWatch(2, null);
    String authorization = 김철수();
    clock.reset();

    // When
    ResultActions result = getWatches(authorization);

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.items", hasSize(4)));
    assertThat(clock.watchReads()).isEqualTo(1);
  }
}
