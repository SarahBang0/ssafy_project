package com.ssafy.bidalarm.watch.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-PLAN-02.5 찜하면 기본 항목 4개 생성 (케이스 1·2·3·5·6·7). 실제로 커밋하는 {@link WatchApiTestBase}를 쓴다. 4번(실패)은
 * 스파이가 컨텍스트를 바꾸므로 {@code WatchDefaultChecklistFailureTest}에 있다.
 */
class WatchDefaultChecklistTest extends WatchApiTestBase {

  private static final List<String> TITLES = List.of("서류 확인", "제안서", "가격 결정", "투찰");
  private static final int ROUNDS = 30;

  /** 찜 대상 종류. 공고와 사전규격이 같은 규칙을 따르는지 둘 다 본다. */
  private enum Target {
    BID(MAIN),
    PRE_SPEC_TARGET(PRE_SPEC);

    final String no;

    Target(String no) {
      this.no = no;
    }
  }

  private ResultActions post(Target target, String authorization) throws Exception {
    return target == Target.BID
        ? postWatch(authorization, target.no)
        : postPreSpecWatch(authorization, target.no);
  }

  private ResultActions delete(Target target, String authorization) throws Exception {
    return target == Target.BID
        ? deleteWatch(authorization, target.no)
        : deletePreSpecWatch(authorization, target.no);
  }

  private long watchIdOf(Target target, long companyId) {
    String column = target == Target.BID ? "bid_no" : "pre_spec_no";
    return jdbc.queryForObject(
        "SELECT id FROM watch WHERE company_id = ? AND " + column + " = ?",
        Long.class,
        companyId,
        target.no);
  }

  private List<Map<String, Object>> items(long watchId) {
    return jdbc.queryForList(
        "SELECT id, title, done, sort_order FROM plan_checklist_item WHERE watch_id = ?"
            + " ORDER BY id",
        watchId);
  }

  private int itemCount(long watchId) {
    return items(watchId).size();
  }

  private void assertDefaultFour(long watchId) {
    List<Map<String, Object>> rows = items(watchId);
    assertThat(rows).extracting(r -> r.get("TITLE")).containsExactlyElementsOf(TITLES);
    assertThat(rows)
        .extracting(r -> ((Number) r.get("SORT_ORDER")).intValue())
        .containsExactly(1, 2, 3, 4);
    assertThat(rows).extracting(r -> r.get("DONE")).containsOnly(false);
  }

  // 1
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[1] 찜이 없으면 찜 201과 함께 기본 항목 4개가 만들어지고 응답은 watchId·stage 두 키다")
  @EnumSource(Target.class)
  void 새로_찜하면_기본_항목_4개가_만들어진다(Target target) throws Exception {
    // Given 찜이 없음

    // When
    ResultActions result = post(target, 김철수());

    // Then 201, 응답 두 키, 항목 4개
    result
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.data.watchId").isNumber())
        .andExpect(jsonPath("$.data.stage").isString())
        .andExpect(jsonPath("$.data.length()").value(2));
    assertDefaultFour(watchIdOf(target, COMPANY_A));
  }

  // 2
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[2] 이미 찜한 대상을 다시 찜하면 200이고 항목은 사용자가 바꾼 그대로다")
  @EnumSource(Target.class)
  void 이미_찜한_대상을_다시_찜해도_항목은_그대로다(Target target) throws Exception {
    // Given 찜한 뒤 기본 항목 하나를 지우고, 하나를 완료하고, 하나를 직접 추가
    post(target, 김철수()).andExpect(status().isCreated());
    long watchId = watchIdOf(target, COMPANY_A);
    assertThat(itemCount(watchId)).as("찜 직후 기본 항목").isEqualTo(4);
    jdbc.update("DELETE FROM plan_checklist_item WHERE watch_id = ? AND sort_order = 4", watchId);
    jdbc.update(
        "UPDATE plan_checklist_item SET done = TRUE WHERE watch_id = ? AND sort_order = 1",
        watchId);
    insertChecklistItem(watchId, "직접 추가", 5);
    List<Map<String, Object>> before = items(watchId);

    // When 이영희가 같은 대상을 다시 찜
    ResultActions result = post(target, 이영희());

    // Then 200이고 항목 행이 전과 똑같다
    result.andExpect(status().isOk());
    assertThat(items(watchId)).isEqualTo(before);
  }

  // 3
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[3] 같은 회사가 같은 대상을 동시에 찜하면 201·200 하나씩이고 찜은 1행, 항목은 4개만이다")
  @EnumSource(Target.class)
  void 동시에_찜해도_항목은_4개만이다(Target target) throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      String authorization = 김철수();
      for (int round = 1; round <= ROUNDS; round++) {
        // Given 라운드마다 찜을 비운다 (항목은 FK CASCADE로 함께 지워진다)
        jdbc.update("DELETE FROM watch WHERE company_id = ?", COMPANY_A);
        CyclicBarrier gate = new CyclicBarrier(2);

        // When 두 스레드가 동시에 POST
        Future<Integer> first = pool.submit(request(target, authorization, gate));
        Future<Integer> second = pool.submit(request(target, authorization, gate));
        List<Integer> statuses = new ArrayList<>(List.of(first.get(), second.get()));

        // Then
        String message = "라운드 " + round + ": " + statuses;
        assertThat(statuses).as(message).containsExactlyInAnyOrder(200, 201);
        assertThat(watchRows(COMPANY_A)).as(message).hasSize(1);
        assertThat(itemCount(watchIdOf(target, COMPANY_A))).as(message).isEqualTo(4);
      }
    } finally {
      pool.shutdownNow();
    }
  }

  private Callable<Integer> request(Target target, String authorization, CyclicBarrier gate) {
    return () -> {
      gate.await(10, TimeUnit.SECONDS);
      MvcResult result = post(target, authorization).andReturn();
      return result.getResponse().getStatus();
    };
  }

  // 5 (회귀 보호)
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[5] 없는 대상을 찜하면 404이고 찜도 항목도 0행이다")
  @EnumSource(Target.class)
  void 없는_대상이면_404이고_찜도_항목도_없다(Target target) throws Exception {
    // Given 없는 번호
    String absent = target == Target.BID ? ABSENT : PRE_SPEC_ABSENT;

    // When
    ResultActions result =
        target == Target.BID ? postWatch(김철수(), absent) : postPreSpecWatch(김철수(), absent);

    // Then
    result
        .andExpect(status().isNotFound())
        .andExpect(
            jsonPath("$.error.code")
                .value(target == Target.BID ? "BID_NOT_FOUND" : "PRE_SPEC_NOT_FOUND"));
    assertThat(watchCount()).isZero();
    assertThat(checklistCount()).isZero();
  }

  // 6
  @Test
  @DisplayName("[6] 찜을 해제하면 항목이 지워지고, 다시 찜하면 새 watchId에 기본 4개가 만들어진다")
  void 해제_뒤_다시_찜하면_새_기본_항목_4개다() throws Exception {
    // Given 찜해서 항목 4개가 있음
    postWatch(김철수(), MAIN).andExpect(status().isCreated());
    long oldWatchId = watchIdOf(Target.BID, COMPANY_A);
    assertThat(itemCount(oldWatchId)).isEqualTo(4);

    // When 해제
    delete(Target.BID, 김철수()).andExpect(status().isOk());

    // Then 항목 0행
    assertThat(checklistCount()).isZero();

    // When 다시 찜
    postWatch(김철수(), MAIN).andExpect(status().isCreated());

    // Then 새 watchId에 기본 4개
    long newWatchId = watchIdOf(Target.BID, COMPANY_A);
    assertThat(newWatchId).isNotEqualTo(oldWatchId);
    assertDefaultFour(newWatchId);
  }

  // 7
  @Test
  @DisplayName("[7] 다른 회사가 같은 공고를 찜해도 서로 영향이 없고, 한쪽이 해제해도 다른 쪽 4개는 그대로다")
  void 다른_회사의_찜과_항목은_서로_영향이_없다() throws Exception {
    // Given 9001이 찜
    postWatch(김철수(), MAIN).andExpect(status().isCreated());
    long watchA = watchIdOf(Target.BID, COMPANY_A);

    // When 9002가 같은 공고를 찜
    postWatch(박민수(), MAIN).andExpect(status().isCreated());
    long watchB = watchIdOf(Target.BID, COMPANY_B);

    // Then 각각 4개
    assertThat(itemCount(watchA)).isEqualTo(4);
    assertThat(itemCount(watchB)).isEqualTo(4);

    // When 9001이 해제
    delete(Target.BID, 김철수()).andExpect(status().isOk());

    // Then 9002의 4개는 그대로
    assertThat(itemCount(watchA)).isZero();
    assertDefaultFour(watchB);
  }
}
