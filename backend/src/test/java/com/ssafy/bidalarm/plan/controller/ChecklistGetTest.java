package com.ssafy.bidalarm.plan.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.plan.mapper.ChecklistMapper;
import com.ssafy.bidalarm.watch.controller.WatchApiTestBase;
import java.util.Map;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FR-PLAN-02.1 체크리스트 조회 {@code GET /api/plans/{watchId}/checklist}. 정렬(sortOrder, itemId), 빈 배열,
 * 404(없음·남의 회사), 400(형식), 포기한 찜도 조회, 401 (케이스 1~6).
 */
class ChecklistGetTest extends WatchApiTestBase {

  // ───────── 도우미 ─────────

  @Autowired private AccessTokenProvider tokenProvider;
  @Autowired SqlSessionFactory sqlSessionFactory;

  /** 베이스의 박민수()가 패키지 전용이라 직접 발급한다. */
  private String 박민수토큰() {
    return "Bearer " + tokenProvider.issue(PARK, COMPANY_B, "OWNER").token();
  }

  /** 체크리스트 GET. 경로 값은 템플릿 변수로 넘긴다. authorization이 null이면 헤더 없음. */
  private ResultActions getChecklist(String authorization, Object watchId) throws Exception {
    MockHttpServletRequestBuilder request = get("/api/plans/{watchId}/checklist", watchId);
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    return mockMvc.perform(request);
  }

  /** done 값까지 정해서 항목 하나를 넣고 itemId를 돌려준다. */
  private long insertItem(long watchId, String title, boolean done, int sortOrder) {
    jdbc.update(
        "INSERT INTO plan_checklist_item (watch_id, title, done, sort_order) VALUES (?, ?, ?, ?)",
        watchId,
        title,
        done,
        sortOrder);
    return jdbc.queryForObject(
        "SELECT id FROM plan_checklist_item WHERE watch_id = ? AND title = ?",
        Long.class,
        watchId,
        title);
  }

  // 1
  @Test
  @DisplayName("[1] 같은 회사 이영희가 조회하면 200, sortOrder 오름차순(같으면 itemId 순) 3개가 네 키로 나오고 다른 찜의 항목은 없다")
  void 같은_회사_회원이_조회하면_정렬된_항목_세_개가_나온다() throws Exception {
    // Given 김철수가 찜한 공고에 항목 3개(sort_order 2·1·1 순서로 넣음, 하나만 완료)와 다른 찜의 항목 1개
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    long otherWatchId = insertBidWatch(COMPANY_A, CLOSED, KIM);
    long third = insertItem(watchId, "투찰", false, 2);
    long first = insertItem(watchId, "서류 확인", false, 1);
    long second = insertItem(watchId, "제안서", true, 1);
    insertItem(otherWatchId, "다른 찜 항목", false, 1);

    // When 같은 회사 이영희가 조회
    ResultActions result = getChecklist(이영희(), watchId);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.items.length()").value(3))
        .andExpect(jsonPath("$.data.items[0].itemId").value(first))
        .andExpect(jsonPath("$.data.items[0].title").value("서류 확인"))
        .andExpect(jsonPath("$.data.items[0].done").value(false))
        .andExpect(jsonPath("$.data.items[0].sortOrder").value(1))
        .andExpect(jsonPath("$.data.items[0].length()").value(4))
        .andExpect(jsonPath("$.data.items[1].itemId").value(second))
        .andExpect(jsonPath("$.data.items[1].title").value("제안서"))
        .andExpect(jsonPath("$.data.items[1].done").value(true))
        .andExpect(jsonPath("$.data.items[1].sortOrder").value(1))
        .andExpect(jsonPath("$.data.items[1].length()").value(4))
        .andExpect(jsonPath("$.data.items[2].itemId").value(third))
        .andExpect(jsonPath("$.data.items[2].title").value("투찰"))
        .andExpect(jsonPath("$.data.items[2].done").value(false))
        .andExpect(jsonPath("$.data.items[2].sortOrder").value(2))
        .andExpect(jsonPath("$.data.items[2].length()").value(4));
  }

  // 1 (#501 리뷰) H2는 행을 늘 id 순서로 읽어 id 정렬을 빼도 위 테스트가 통과한다. 그래서 SQL 문장으로 본다
  @Test
  @DisplayName("[1] 조회 SQL은 sort_order가 같을 때 id 오름차순으로 정렬한다")
  void 조회_SQL은_sort_order_다음에_id로_정렬한다() {
    String sql =
        sqlSessionFactory
            .getConfiguration()
            .getMappedStatement(ChecklistMapper.class.getName() + ".findItems")
            .getBoundSql(Map.of("watchId", 1L))
            .getSql();

    assertThat(sql).containsIgnoringWhitespaces("ORDER BY sort_order ASC, id ASC");
  }

  // 2
  @Test
  @DisplayName("[2] 항목이 없는 찜은 200이고 items는 null이 아닌 빈 배열이다")
  void 항목이_없는_찜은_빈_배열을_준다() throws Exception {
    // Given 항목이 없는 찜
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = getChecklist(김철수(), watchId);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.items").isArray())
        .andExpect(jsonPath("$.data.items").isEmpty());
  }

  // 3
  @Test
  @DisplayName("[3] 없는 watchId는 404 WATCH_NOT_FOUND다")
  void 없는_watchId는_404를_준다() throws Exception {
    // Given 어떤 찜도 없는 id
    long absent = 99999999L;

    // When
    ResultActions result = getChecklist(김철수(), absent);

    // Then
    result
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("WATCH_NOT_FOUND"));
  }

  // 3
  @Test
  @DisplayName("[3] 항목이 있는 다른 회사 찜은 404 WATCH_NOT_FOUND다")
  void 다른_회사_찜은_항목이_있어도_404를_준다() throws Exception {
    // Given 회사 9001의 찜에 항목이 있다
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    insertItem(watchId, "서류 확인", false, 1);

    // When 회사 9002 박민수가 조회
    ResultActions result = getChecklist(박민수토큰(), watchId);

    // Then
    result
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("WATCH_NOT_FOUND"));
  }

  // 4
  @Test
  @DisplayName("[4] watchId가 숫자가 아니면 400 INVALID_INPUT이다")
  void watchId가_숫자가_아니면_400을_준다() throws Exception {
    // Given 숫자가 아닌 경로 값 abc

    // When
    ResultActions result = getChecklist(김철수(), "abc");

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 5
  @Test
  @DisplayName("[5] 포기한 찜도 200이고 항목이 나온다")
  void 포기한_찜도_항목이_나온다() throws Exception {
    // Given 포기한 찜(gave_up_at 있음)에 항목 1개
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM, "NOTICE", "2026-11-30 12:00:00", null);
    long itemId = insertItem(watchId, "서류 확인", false, 1);

    // When
    ResultActions result = getChecklist(김철수(), watchId);

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.items.length()").value(1))
        .andExpect(jsonPath("$.data.items[0].itemId").value(itemId));
  }

  // 6
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[6] 헤더가 없거나 토큰이 잘못되면 401이다")
  @NullSource
  @ValueSource(strings = {"Bearer not-a-valid-token"})
  void 인증이_없거나_잘못되면_401을_준다(String authorization) throws Exception {
    // Given 찜 하나
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = getChecklist(authorization, watchId);

    // Then
    result.andExpect(status().isUnauthorized());
  }
}
