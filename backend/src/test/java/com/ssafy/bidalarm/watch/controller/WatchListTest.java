package com.ssafy.bidalarm.watch.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-WATCH-03.1 내 찜 목록 뼈대 {@code GET /api/watches}. 공고 찜만, 회사 단위, 최신 차수 카드, 데이터 이상 걸러내기 (케이스 1~11.
 * 12는 01.1·02.1 기존 테스트를 그대로 돌려 확인한다). 순서와 쪽은 03.3({@link WatchListSortTest}·{@link
 * WatchListPageTest})이 확인한다.
 */
@ExtendWith(OutputCaptureExtension.class)
class WatchListTest extends WatchApiTestBase {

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

  // 1
  @Test
  @DisplayName("[1] 공고 찜 1개면 200과 목록 모양, 항목의 07 필드가 모두 있다")
  void 공고_찜_하나면_목록_모양과_항목_필드를_준다() throws Exception {
    // Given 김철수 회사가 MAIN을 찜 (기본 stage NOTICE, 메모·포기 없음)
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = getWatches(김철수());

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.page").value(1))
        .andExpect(jsonPath("$.data.size").value(20))
        .andExpect(jsonPath("$.data.totalCount").value(1))
        .andExpect(jsonPath("$.data.items[0].watchId").value(watchId))
        .andExpect(jsonPath("$.data.items[0].targetType").value("BID"))
        .andExpect(jsonPath("$.data.items[0]", hasKey("preSpec")))
        .andExpect(jsonPath("$.data.items[0].preSpec").value(nullValue()))
        .andExpect(jsonPath("$.data.items[0]", hasKey("memo")))
        .andExpect(jsonPath("$.data.items[0].memo").value(nullValue()))
        .andExpect(jsonPath("$.data.items[0].stage").value("NOTICE"))
        .andExpect(jsonPath("$.data.items[0]", hasKey("gaveUpAt")))
        .andExpect(jsonPath("$.data.items[0].gaveUpAt").value(nullValue()))
        .andExpect(jsonPath("$.data.items[0].closeAt").value("2026-12-21T10:00:00+09:00"))
        .andExpect(jsonPath("$.data.items[0].closed").value(false))
        .andExpect(jsonPath("$.data.items[0].canceled").value(false))
        .andExpect(jsonPath("$.data.items[0].bid.bidNoticeNo").value(MAIN));
  }

  // 2
  @Test
  @DisplayName(
      "[2] 정정 차수가 있으면 bid는 최신 001 차수 값이고 watched true, score 없음, 항목 closeAt은 bid.closeAt과 같다")
  void 정정_차수가_있으면_카드는_최신_차수_값이다() throws Exception {
    // Given MAIN은 차수 000(마감 12/20 10:00)과 001(마감 12/21 10:00)이 있고 김철수 회사가 찜
    insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = getWatches(김철수());

    // Then 001 차수 값
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.items[0].bid.bidNoticeNo").value(MAIN))
        .andExpect(jsonPath("$.data.items[0].bid.bidNoticeOrd").value("001"))
        .andExpect(jsonPath("$.data.items[0].bid.title").value("제목 " + MAIN + "-001"))
        .andExpect(jsonPath("$.data.items[0].bid.closeAt").value("2026-12-21T10:00:00+09:00"))
        .andExpect(jsonPath("$.data.items[0].bid.watched").value(true))
        .andExpect(jsonPath("$.data.items[0].bid", not(hasKey("score"))))
        .andExpect(jsonPath("$.data.items[0].closeAt").value("2026-12-21T10:00:00+09:00"));
  }

  // 3
  @Test
  @DisplayName("[3] 공고 찜 3개면 마감순(마감 전은 빠른 순, 마감 지난 것은 뒤)으로 나온다")
  void 찜_세_개는_마감순이다() throws Exception {
    // Given MAIN → CLOSED → CANCELED 순서로 찜
    long first = insertBidWatch(COMPANY_A, MAIN, KIM);
    long second = insertBidWatch(COMPANY_A, CLOSED, KIM);
    long third = insertBidWatch(COMPANY_A, CANCELED, KIM);

    // When
    ResultActions result = getWatches(김철수());

    // Then 마감 전 CANCELED(12/20) → MAIN(12/21), 마감 지난 CLOSED(2020)가 맨 뒤
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.totalCount").value(3))
        .andExpect(
            jsonPath("$.data.items[*].watchId", contains((int) third, (int) first, (int) second)))
        .andExpect(jsonPath("$.data.items[*].bid.bidNoticeNo", contains(CANCELED, MAIN, CLOSED)));
  }

  // 4
  @Test
  @DisplayName("[4] 두 회사가 찜했어도 김철수·이영희는 9001 것만, totalCount도 자기 회사만 본다")
  void 다른_회사_찜은_목록과_건수에_없다() throws Exception {
    // Given 9001은 MAIN, 9002는 CLOSED·CANCELED를 찜
    insertBidWatch(COMPANY_A, MAIN, KIM);
    insertBidWatch(COMPANY_B, CLOSED, PARK);
    insertBidWatch(COMPANY_B, CANCELED, PARK);

    // When 같은 회사의 김철수·이영희가 조회
    ResultActions kim = getWatches(김철수());
    ResultActions lee = getWatches(이영희());

    // Then 둘 다 9001 것 하나뿐
    for (ResultActions result : new ResultActions[] {kim, lee}) {
      result
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.data.items", hasSize(1)))
          .andExpect(jsonPath("$.data.items[0].bid.bidNoticeNo").value(MAIN))
          .andExpect(jsonPath("$.data.totalCount").value(1));
    }
  }

  // 5
  @Test
  @DisplayName("[5] 메모·PREP 단계·포기한 찜은 값 그대로이고 gaveUpAt은 +09:00 ISO이며 목록에 남는다")
  void 메모_단계_포기_시각은_행_값_그대로이고_포기한_찜도_나온다() throws Exception {
    // Given PREP 단계, 메모, 포기 시각이 있는 찜
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM, "PREP", "2026-12-01 14:30:00", "서류 확인 필요");

    // When
    ResultActions result = getWatches(김철수());

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.totalCount").value(1))
        .andExpect(jsonPath("$.data.items[0].watchId").value(watchId))
        .andExpect(jsonPath("$.data.items[0].memo").value("서류 확인 필요"))
        .andExpect(jsonPath("$.data.items[0].stage").value("PREP"))
        .andExpect(jsonPath("$.data.items[0].gaveUpAt").value("2026-12-01T14:30:00+09:00"));
  }

  // 6
  @Test
  @DisplayName("[6] 찜이 없으면 200이고 items는 빈 배열, totalCount 0이다")
  void 찜이_없으면_빈_목록이다() throws Exception {
    // Given 김철수 회사에 찜 없음

    // When
    ResultActions result = getWatches(김철수());

    // Then 오류가 아니다
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.items", hasSize(0)))
        .andExpect(jsonPath("$.data.page").value(1))
        .andExpect(jsonPath("$.data.size").value(20))
        .andExpect(jsonPath("$.data.totalCount").value(0));
  }

  // 7
  @Test
  @DisplayName("[7] 성공 수집이 있으면 collectedAt은 마지막 성공 끝 시각 +09:00이다 (실패·사전규격 수집은 제외)")
  void 성공_수집이_있으면_collectedAt은_마지막_성공_끝이다() throws Exception {
    // Given BID 성공 08시·10시, 더 늦은 BID 실패 12시, PRE_SPEC 성공 13시
    insertCollectLog("BID", "SUCCESS", "2026-12-01 08:00:00");
    insertCollectLog("BID", "SUCCESS", "2026-12-01 10:00:00");
    insertCollectLog("BID", "FAILED", "2026-12-01 12:00:00");
    insertCollectLog("PRE_SPEC", "SUCCESS", "2026-12-01 13:00:00");
    insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = getWatches(김철수());

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.collectedAt").value("2026-12-01T10:00:00+09:00"))
        .andExpect(jsonPath("$.data.items", hasSize(1)));
  }

  @Test
  @DisplayName("[7] 성공 수집이 없으면 collectedAt은 null이고 나머지는 정상이다")
  void 성공_수집이_없으면_collectedAt은_null이고_나머지는_정상이다() throws Exception {
    // Given 수집 이력 없음, 찜 1
    insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = getWatches(김철수());

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data", hasKey("collectedAt")))
        .andExpect(jsonPath("$.data.collectedAt").value(nullValue()))
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.totalCount").value(1));
  }

  // 8
  @Test
  @DisplayName(
      "[8] 최신 차수 bid_notice가 없는 찜은 500 없이 그 항목만 items·totalCount에서 빠지고 WARN에 watchId·bidNo를 남긴다")
  void 공고_행이_없는_찜은_빠지고_WARN_로그를_남긴다(CapturedOutput output) throws Exception {
    // Given bid 행만 있는 공고의 찜(데이터 이상) 1과 정상 찜 1
    insertBidWithoutNotice();
    long brokenId = insertBidWatch(COMPANY_A, NO_NOTICE, KIM);
    long okId = insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = getWatches(김철수());

    // Then 정상 찜만 나오고 건수도 1
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.items", hasSize(1)))
        .andExpect(jsonPath("$.data.items[0].watchId").value(okId))
        .andExpect(jsonPath("$.data.items[0].bid.bidNoticeNo").value(MAIN))
        .andExpect(jsonPath("$.data.totalCount").value(1));
    // And WARN 로그에 watchId·bidNo (같은 줄)
    assertThat(output.getAll().lines())
        .anyMatch(
            line ->
                line.contains("WARN")
                    && line.contains(String.valueOf(brokenId))
                    && line.contains(NO_NOTICE));
  }

  // 9
  @Test
  @DisplayName("[9] 사전규격 찜도 items·totalCount에 든다 (FR-WATCH-03.4가 바꿈)")
  void 사전규격_찜도_목록에_든다() throws Exception {
    // Given 김철수 회사가 사전규격 1과 공고 1을 찜
    long preSpecWatchId = insertPreSpecWatch(COMPANY_A, PRE_SPEC, KIM);
    long bidWatchId = insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = getWatches(김철수());

    // Then 두 종류 모두 (순서는 03.4 정렬 테스트가 본다)
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(2)))
        .andExpect(
            jsonPath(
                "$.data.items[?(@.watchId == %d)].targetType".formatted(bidWatchId),
                contains("BID")))
        .andExpect(
            jsonPath(
                "$.data.items[?(@.watchId == %d)].targetType".formatted(preSpecWatchId),
                contains("PRE_SPEC")))
        .andExpect(jsonPath("$.data.totalCount").value(2));
  }

  // 10
  @Test
  @DisplayName("[10] 마감 지난 공고·취소 공고 찜도 목록에 있고 closed·canceled는 true다")
  void 마감_지난_공고와_취소_공고_찜도_목록에_있다() throws Exception {
    // Given 마감이 지난 CLOSED와 취소 CANCELED를 찜
    insertBidWatch(COMPANY_A, CLOSED, KIM);
    insertBidWatch(COMPANY_A, CANCELED, KIM);

    // When
    ResultActions result = getWatches(김철수());

    // Then 둘 다 나오고 CLOSED는 closed만, CANCELED는 canceled만 true (CANCELED 마감은 12/20으로 아직 전)
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.items", hasSize(2)))
        .andExpect(jsonPath("$.data.totalCount").value(2))
        .andExpect(jsonPath(itemOf(CLOSED) + ".closed", contains(true)))
        .andExpect(jsonPath(itemOf(CLOSED) + ".canceled", contains(false)))
        .andExpect(jsonPath(itemOf(CANCELED) + ".closed", contains(false)))
        .andExpect(jsonPath(itemOf(CANCELED) + ".canceled", contains(true)));
  }

  private static String itemOf(String bidNo) {
    return "$.data.items[?(@.bid.bidNoticeNo == '" + bidNo + "')]";
  }

  // 11 (회귀 보호)
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[11] Access가 없거나 잘못되면 401 UNAUTHORIZED이다")
  @NullSource
  @ValueSource(strings = {"Bearer abc"})
  void 헤더가_없거나_잘못된_토큰이면_401이다(String authorization) throws Exception {
    // Given 9001 찜 한 개
    insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = getWatches(authorization);

    // Then
    result
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }
}
