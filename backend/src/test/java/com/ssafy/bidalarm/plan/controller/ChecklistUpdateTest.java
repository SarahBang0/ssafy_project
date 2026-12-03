package com.ssafy.bidalarm.plan.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import com.ssafy.bidalarm.watch.controller.WatchApiTestBase;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FR-PLAN-02.3 체크리스트 항목 수정 {@code PATCH /api/checklist-items/{itemId}}. 완료 토글, 제목 정리·100자, 400 검사,
 * 멱등, 404, 포기한 찜, 401 (케이스 1~4·6~8·10). 케이스 5·9는 {@code ChecklistUpdateServiceTest}.
 */
class ChecklistUpdateTest extends WatchApiTestBase {

  // ───────── 도우미 ─────────

  @Autowired private AccessTokenProvider tokenProvider;

  private String 박민수토큰() {
    return "Bearer " + tokenProvider.issue(PARK, COMPANY_B, "OWNER").token();
  }

  /** 수정 PATCH. body가 null이면 본문·Content-Type 없음, authorization이 null이면 헤더 없음. */
  private ResultActions patchItem(String authorization, Object itemId, String body)
      throws Exception {
    MockHttpServletRequestBuilder request = patch("/api/checklist-items/{itemId}", itemId);
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    if (body != null) {
      request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
    return mockMvc.perform(request);
  }

  private String titleBody(String title) throws Exception {
    return objectMapper.writeValueAsString(Map.of("title", title));
  }

  /** 항목을 넣고 id를 돌려준다. done이 true면 완료로 만든다. */
  private long insertItem(long watchId, String title, int sortOrder, boolean done) {
    insertChecklistItem(watchId, title, sortOrder);
    long id =
        jdbc.queryForObject(
            "SELECT id FROM plan_checklist_item WHERE watch_id = ? AND title = ? AND sort_order = ?",
            Long.class,
            watchId,
            title,
            sortOrder);
    if (done) {
      jdbc.update("UPDATE plan_checklist_item SET done = TRUE WHERE id = ?", id);
    }
    return id;
  }

  private Map<String, Object> itemRow(long itemId) {
    return jdbc.queryForMap("SELECT * FROM plan_checklist_item WHERE id = ?", itemId);
  }

  private List<Map<String, Object>> otherRows(long watchId, long itemId) {
    return jdbc.queryForList(
        "SELECT * FROM plan_checklist_item WHERE watch_id = ? AND id <> ? ORDER BY id",
        watchId,
        itemId);
  }

  // 1
  @Test
  @DisplayName("[1] 이영희가 미완료는 done=true, 완료는 done=false로 보내면 200 네 키가 나오고 done만 바뀌며 다른 항목은 그대로다")
  void done만_보내면_done만_바뀌고_네_키를_준다() throws Exception {
    // Given 김철수가 찜한 공고에 항목 2개(하나는 완료)
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    long open = insertItem(watchId, "서류 확인", 1, false);
    long closed = insertItem(watchId, "투찰", 4, true);
    Map<String, Object> closedBefore = itemRow(closed);
    Map<String, Object> openBefore = itemRow(open);

    // When 같은 회사 이영희가 미완료 항목에 true
    ResultActions first = patchItem(이영희(), open, "{\"done\":true}");

    // Then
    first
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.itemId").value(open))
        .andExpect(jsonPath("$.data.title").value("서류 확인"))
        .andExpect(jsonPath("$.data.done").value(true))
        .andExpect(jsonPath("$.data.sortOrder").value(1))
        .andExpect(jsonPath("$.data.length()").value(4));
    Map<String, Object> openAfter = itemRow(open);
    assertThat(openAfter.get("DONE")).isEqualTo(true);
    assertThat(openAfter.get("TITLE")).isEqualTo(openBefore.get("TITLE"));
    assertThat(openAfter.get("SORT_ORDER")).isEqualTo(openBefore.get("SORT_ORDER"));
    assertThat(openAfter.get("WATCH_ID")).isEqualTo(openBefore.get("WATCH_ID"));
    assertThat(itemRow(closed)).isEqualTo(closedBefore);

    // When 완료 항목에 false
    ResultActions second = patchItem(이영희(), closed, "{\"done\":false}");

    // Then
    second
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.itemId").value(closed))
        .andExpect(jsonPath("$.data.title").value("투찰"))
        .andExpect(jsonPath("$.data.done").value(false))
        .andExpect(jsonPath("$.data.sortOrder").value(4));
    assertThat(itemRow(closed).get("DONE")).isEqualTo(false);
  }

  // 2
  @Test
  @DisplayName("[2] 완료된 항목에 title만 보내면 제목만 바뀌고 done은 true 그대로다")
  void title만_보내면_done은_그대로다() throws Exception {
    // Given 완료된 항목
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    long itemId = insertItem(watchId, "서류 확인", 1, true);

    // When
    ResultActions result = patchItem(김철수(), itemId, titleBody("서류 다시 확인"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.title").value("서류 다시 확인"))
        .andExpect(jsonPath("$.data.done").value(true));
    Map<String, Object> row = itemRow(itemId);
    assertThat(row.get("TITLE")).isEqualTo("서류 다시 확인");
    assertThat(row.get("DONE")).isEqualTo(true);
  }

  // 2
  @Test
  @DisplayName("[2] 완료된 항목에 title과 done=false를 함께 보내면 둘 다 바뀐다")
  void title과_done을_같이_보내면_둘_다_바뀐다() throws Exception {
    // Given 완료된 항목
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    long itemId = insertItem(watchId, "서류 확인", 1, true);

    // When
    ResultActions result = patchItem(김철수(), itemId, "{\"title\":\"서류 다시 확인\",\"done\":false}");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.title").value("서류 다시 확인"))
        .andExpect(jsonPath("$.data.done").value(false));
    Map<String, Object> row = itemRow(itemId);
    assertThat(row.get("TITLE")).isEqualTo("서류 다시 확인");
    assertThat(row.get("DONE")).isEqualTo(false);
  }

  // 3
  // 이모지 100자(UTF-16 200) 저장은 H2가 VARCHAR(100)을 UTF-16 길이로 세어 막으므로 없는 itemId로 길이 검사 통과만 본다.
  @Test
  @DisplayName("[3] 앞뒤의 일반·전각 공백이 붙은 한글 100자는 200이고 정리된 100자로 저장된다")
  void 백_자_제목은_앞뒤_공백을_지우고_저장된다() throws Exception {
    // Given 항목 하나와 앞뒤 공백이 붙은 한글 100자
    String hundred = "가".repeat(100);
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    long itemId = insertItem(watchId, "서류 확인", 1, false);

    // When
    ResultActions result = patchItem(김철수(), itemId, titleBody(" \u3000 " + hundred + " \u3000 "));

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.title").value(hundred));
    assertThat(itemRow(itemId).get("TITLE")).isEqualTo(hundred);
  }

  // 3
  @Test
  @DisplayName("[3] 없는 itemId에 이모지 100자면 길이 검사를 통과해 400이 아니라 404 WATCH_NOT_FOUND다")
  void 없는_항목에_이모지_백_자는_404다() throws Exception {
    // Given 이모지 100자 (코드포인트 100, UTF-16 200자). UTF-16으로 세면 400이다
    String hundred = "😀".repeat(100);
    assertThat(hundred.codePointCount(0, hundred.length())).isEqualTo(100);

    // When
    ResultActions result = patchItem(김철수(), 99999999L, titleBody(hundred));

    // Then
    result
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("WATCH_NOT_FOUND"));
  }

  // 3
  @Test
  @DisplayName("[3] 이모지 101자는 400 INVALID_INPUT이고 행이 그대로다")
  void 코드포인트_101자_제목은_400을_준다() throws Exception {
    // Given 항목 하나와 코드포인트 101자
    String over = "😀".repeat(101);
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    long itemId = insertItem(watchId, "서류 확인", 1, false);
    Map<String, Object> before = itemRow(itemId);

    // When
    ResultActions result = patchItem(김철수(), itemId, titleBody(over));

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertThat(itemRow(itemId)).isEqualTo(before);
  }

  // 4
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[4] 본문이 없거나 키가 없거나 값 형식이 틀리면 400 INVALID_INPUT이고 행이 그대로다")
  @NullSource
  @ValueSource(
      strings = {
        "{}",
        "{\"foo\":1}",
        "{\"done\":null}",
        "{\"done\":\"true\"}",
        "{\"done\":1}",
        "{\"title\":null}",
        "{\"title\":123}",
        "{\"title\":{}}",
        "{\"title\":\"\"}",
        "{\"title\":\"\u3000\u3000\"}",
        "{\"done\":true,\"title\":\"\"}"
      })
  void 본문이_올바르지_않으면_400을_준다(String body) throws Exception {
    // Given 항목 하나 (본문이 null이면 본문 없음)
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    long itemId = insertItem(watchId, "서류 확인", 1, false);
    Map<String, Object> before = itemRow(itemId);

    // When
    ResultActions result = patchItem(김철수(), itemId, body);

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertThat(itemRow(itemId)).isEqualTo(before);
  }

  // 6
  @Test
  @DisplayName("[6] 같은 값 done=true를 두 번 보내면 두 번 다 200이고 값이 그대로다")
  void 같은_값을_두_번_보내도_200이다() throws Exception {
    // Given 완료된 항목
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    long itemId = insertItem(watchId, "서류 확인", 1, true);

    // When & Then
    for (int i = 0; i < 2; i++) {
      patchItem(김철수(), itemId, "{\"done\":true}")
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.data.title").value("서류 확인"))
          .andExpect(jsonPath("$.data.done").value(true))
          .andExpect(jsonPath("$.data.sortOrder").value(1));
    }
    assertThat(itemRow(itemId).get("DONE")).isEqualTo(true);
  }

  // 7
  @Test
  @DisplayName("[7] 없는 itemId는 404 WATCH_NOT_FOUND다")
  void 없는_itemId는_404를_준다() throws Exception {
    // Given 어떤 항목도 없는 id

    // When
    ResultActions result = patchItem(김철수(), 99999999L, "{\"done\":true}");

    // Then
    result
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("WATCH_NOT_FOUND"));
  }

  // 7
  @Test
  @DisplayName("[7] 다른 회사 찜의 항목은 404 WATCH_NOT_FOUND이고 행이 그대로다")
  void 다른_회사_항목은_404를_주고_바뀌지_않는다() throws Exception {
    // Given 회사 9001의 찜에 달린 항목
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    long itemId = insertItem(watchId, "서류 확인", 1, false);
    Map<String, Object> before = itemRow(itemId);

    // When 회사 9002 박민수가 수정
    ResultActions result = patchItem(박민수토큰(), itemId, "{\"done\":true}");

    // Then
    result
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("WATCH_NOT_FOUND"));
    assertThat(itemRow(itemId)).isEqualTo(before);
  }

  // 7
  @Test
  @DisplayName("[7] itemId가 숫자가 아니면 400 INVALID_INPUT이다")
  void itemId가_숫자가_아니면_400을_준다() throws Exception {
    // Given 숫자가 아닌 경로 값 abc

    // When
    ResultActions result = patchItem(김철수(), "abc", "{\"done\":true}");

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 8
  @Test
  @DisplayName("[8] 포기한 찜의 항목도 200이고 저장된다")
  void 포기한_찜의_항목도_수정된다() throws Exception {
    // Given 포기한 찜(gave_up_at 있음)의 항목
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM, "NOTICE", "2026-11-30 12:00:00", null);
    long itemId = insertItem(watchId, "서류 확인", 1, false);

    // When
    ResultActions result = patchItem(김철수(), itemId, "{\"done\":true}");

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.done").value(true));
    assertThat(itemRow(itemId).get("DONE")).isEqualTo(true);
    assertThat(otherRows(watchId, itemId)).isEmpty();
  }

  // 10
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[10] 헤더가 없거나 토큰이 잘못되면 401이고 행이 그대로다")
  @NullSource
  @ValueSource(strings = {"Bearer not-a-valid-token"})
  void 인증이_없거나_잘못되면_401을_준다(String authorization) throws Exception {
    // Given 항목 하나
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    long itemId = insertItem(watchId, "서류 확인", 1, false);
    Map<String, Object> before = itemRow(itemId);

    // When
    ResultActions result = patchItem(authorization, itemId, "{\"done\":true}");

    // Then
    result.andExpect(status().isUnauthorized());
    assertThat(itemRow(itemId)).isEqualTo(before);
  }
}
