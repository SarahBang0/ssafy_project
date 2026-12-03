package com.ssafy.bidalarm.plan.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
 * FR-PLAN-02.2 체크리스트 항목 추가 {@code POST /api/plans/{watchId}/checklist}. 번호 매기기(맨 뒤), 제목 정리·100자,
 * 400 검사 순서, 404, 포기한 찜, 401 (케이스 1~8·10). 케이스 9는 {@code ChecklistAddServiceTest}.
 */
class ChecklistAddTest extends WatchApiTestBase {

  // ───────── 도우미 ─────────

  @Autowired private AccessTokenProvider tokenProvider;

  private String 박민수토큰() {
    return "Bearer " + tokenProvider.issue(PARK, COMPANY_B, "OWNER").token();
  }

  /** 추가 POST. body가 null이면 본문·Content-Type 없음, authorization이 null이면 헤더 없음. */
  private ResultActions postChecklist(String authorization, Object watchId, String body)
      throws Exception {
    MockHttpServletRequestBuilder request = post("/api/plans/{watchId}/checklist", watchId);
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    if (body != null) {
      request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
    return mockMvc.perform(request);
  }

  /** {"title": …} 본문. 특수문자는 JSON으로 이스케이프된다. */
  private String titleBody(String title) throws Exception {
    return objectMapper.writeValueAsString(Map.of("title", title));
  }

  private long idOf(ResultActions result) throws Exception {
    return objectMapper
        .readTree(result.andReturn().getResponse().getContentAsString())
        .path("data")
        .path("itemId")
        .asLong();
  }

  private int itemCount(long watchId) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM plan_checklist_item WHERE watch_id = ?", Integer.class, watchId);
  }

  /** 이 테스트의 두 회사 찜에 달린 항목 전체 수 (베이스의 checklistCount는 패키지 전용이라 직접 센다). */
  private int allItemCount() {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM plan_checklist_item c JOIN watch w ON c.watch_id = w.id"
            + " WHERE w.company_id IN (?, ?)",
        Integer.class,
        COMPANY_A,
        COMPANY_B);
  }

  private Map<String, Object> itemRow(long itemId) {
    return jdbc.queryForMap("SELECT * FROM plan_checklist_item WHERE id = ?", itemId);
  }

  // 1
  @Test
  @DisplayName("[1] 이영희가 같은 제목을 추가하면 201 네 키가 나오고 맨 뒤 번호(5)로 한 행 늘며 기존 항목은 그대로다")
  void 항목을_추가하면_맨_뒤_번호로_저장되고_201을_준다() throws Exception {
    // Given 항목 2개(sort_order 1·4, 하나는 「참가자격 확인」)인 찜, 다른 찜에는 sort_order 9
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    long otherWatchId = insertBidWatch(COMPANY_A, CLOSED, KIM);
    insertChecklistItem(watchId, "참가자격 확인", 1);
    insertChecklistItem(watchId, "투찰", 4);
    insertChecklistItem(otherWatchId, "다른 찜 항목", 9);
    List<Map<String, Object>> before =
        jdbc.queryForList(
            "SELECT * FROM plan_checklist_item WHERE watch_id = ? ORDER BY id", watchId);

    // When 같은 회사 이영희가 같은 제목을 추가
    ResultActions result = postChecklist(이영희(), watchId, titleBody("참가자격 확인"));

    // Then
    result
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.title").value("참가자격 확인"))
        .andExpect(jsonPath("$.data.done").value(false))
        .andExpect(jsonPath("$.data.sortOrder").value(5))
        .andExpect(jsonPath("$.data.length()").value(4));
    long itemId = idOf(result);
    Map<String, Object> row = itemRow(itemId);
    assertThat(row.get("TITLE")).isEqualTo("참가자격 확인");
    assertThat(row.get("DONE")).isEqualTo(false);
    assertThat(((Number) row.get("SORT_ORDER")).intValue()).isEqualTo(5);
    assertThat(asLong(row.get("WATCH_ID"))).isEqualTo(watchId);
    assertThat(itemCount(watchId)).isEqualTo(3);
    assertThat(
            jdbc.queryForList(
                "SELECT * FROM plan_checklist_item WHERE watch_id = ? AND id <> ? ORDER BY id",
                watchId,
                itemId))
        .isEqualTo(before);
  }

  // 2
  @Test
  @DisplayName("[2] 항목이 없는 찜에 추가하면 201이고 sortOrder는 1이다")
  void 항목이_없는_찜에_추가하면_sortOrder가_1이다() throws Exception {
    // Given 항목이 없는 찜
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = postChecklist(김철수(), watchId, titleBody("서류 확인"));

    // Then
    result.andExpect(status().isCreated()).andExpect(jsonPath("$.data.sortOrder").value(1));
    assertThat(itemCount(watchId)).isEqualTo(1);
  }

  // 3
  @Test
  @DisplayName("[3] 앞뒤의 일반·전각 공백만 지워지고 가운데 공백 2칸·줄바꿈은 응답과 DB에 그대로다")
  void 앞뒤_공백만_지우고_가운데는_그대로_둔다() throws Exception {
    // Given 앞뒤에 일반·전각 공백, 가운데에 공백 2칸과 줄바꿈이 있는 제목
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);
    String input = " \u3000 서류  확인\n둘째 줄 \u3000 ";
    String expected = "서류  확인\n둘째 줄";

    // When
    ResultActions result = postChecklist(김철수(), watchId, titleBody(input));

    // Then
    result.andExpect(status().isCreated()).andExpect(jsonPath("$.data.title").value(expected));
    assertThat(itemRow(idOf(result)).get("TITLE")).isEqualTo(expected);
  }

  // 4
  // 이모지 100자(UTF-16 200) 저장은 H2가 VARCHAR(100)을 UTF-16 길이로 세어 막으므로 로컬 MySQL에서 확인한다 (TDD 기록 「결과」).
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[4] 한글 100자는 앞뒤 공백이 붙어도 201이고 100자 그대로 저장된다")
  @ValueSource(strings = {"none", "spaces"})
  void 백_자_제목은_저장된다(String padding) throws Exception {
    // Given 한글 100자
    String hundred = "가".repeat(100);
    String input = "spaces".equals(padding) ? " " + hundred + " " : hundred;
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = postChecklist(김철수(), watchId, titleBody(input));

    // Then
    result.andExpect(status().isCreated()).andExpect(jsonPath("$.data.title").value(hundred));
    assertThat(itemRow(idOf(result)).get("TITLE")).isEqualTo(hundred);
  }

  // 4
  @Test
  @DisplayName("[4] 없는 찜에 이모지 100자면 길이 검사를 통과해 400이 아니라 404 WATCH_NOT_FOUND다")
  void 없는_찜에_이모지_백_자는_404다() throws Exception {
    // Given 이모지 100자 (코드포인트 100, UTF-16 200자). 행을 쓰지 않아 H2 길이와 무관하고, UTF-16으로 세면 400이다
    String hundred = "😀".repeat(100);
    assertThat(hundred.codePointCount(0, hundred.length())).isEqualTo(100);
    assertThat(hundred.length()).isEqualTo(200);

    // When
    ResultActions result = postChecklist(김철수(), 99999999L, titleBody(hundred));

    // Then
    result
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("WATCH_NOT_FOUND"));
  }

  // 4
  @Test
  @DisplayName("[4] 이모지 101자는 400 INVALID_INPUT이고 행이 생기지 않는다")
  void 코드포인트_101자_제목은_400을_준다() throws Exception {
    // Given 코드포인트 101자
    String over = "😀".repeat(101);
    assertThat(over.codePointCount(0, over.length())).isEqualTo(101);
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = postChecklist(김철수(), watchId, titleBody(over));

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertThat(itemCount(watchId)).isZero();
  }

  // 5
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[5] 제목이 비었거나 문자열이 아니거나 본문이 없으면 400 INVALID_INPUT이고 행이 생기지 않는다")
  @NullSource
  @ValueSource(
      strings = {
        "{\"title\":\"\"}",
        "{\"title\":\"\u3000\u3000 \"}",
        "{}",
        "{\"title\":null}",
        "{\"title\":123}",
        "{\"title\":{}}"
      })
  void 제목이_올바르지_않으면_400을_준다(String body) throws Exception {
    // Given 찜 하나 (본문이 null이면 본문 없음)
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = postChecklist(김철수(), watchId, body);

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertThat(allItemCount()).isZero();
  }

  // 6
  @Test
  @DisplayName("[6] 없는 watchId에 빈 제목을 보내면 404가 아니라 400이다")
  void 없는_찜이어도_빈_제목이면_400을_준다() throws Exception {
    // Given 어떤 찜도 없는 id

    // When
    ResultActions result = postChecklist(김철수(), 99999999L, titleBody(""));

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  // 7
  @Test
  @DisplayName("[7] 없는 watchId는 404 WATCH_NOT_FOUND이고 행이 없다")
  void 없는_watchId는_404를_준다() throws Exception {
    // Given 어떤 찜도 없는 id

    // When
    ResultActions result = postChecklist(김철수(), 99999999L, titleBody("서류 확인"));

    // Then
    result
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("WATCH_NOT_FOUND"));
    assertThat(allItemCount()).isZero();
  }

  // 7
  @Test
  @DisplayName("[7] 다른 회사의 찜은 404 WATCH_NOT_FOUND이고 행이 없다")
  void 다른_회사_찜은_404를_준다() throws Exception {
    // Given 회사 9001의 찜
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);

    // When 회사 9002 박민수가 추가
    ResultActions result = postChecklist(박민수토큰(), watchId, titleBody("서류 확인"));

    // Then
    result
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("WATCH_NOT_FOUND"));
    assertThat(itemCount(watchId)).isZero();
  }

  // 7
  @Test
  @DisplayName("[7] watchId가 숫자가 아니면 400 INVALID_INPUT이고 행이 없다")
  void watchId가_숫자가_아니면_400을_준다() throws Exception {
    // Given 숫자가 아닌 경로 값 abc

    // When
    ResultActions result = postChecklist(김철수(), "abc", titleBody("서류 확인"));

    // Then
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertThat(allItemCount()).isZero();
  }

  // 8
  @Test
  @DisplayName("[8] 포기한 찜에도 추가되어 201이다")
  void 포기한_찜에도_추가된다() throws Exception {
    // Given 포기한 찜(gave_up_at 있음)
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM, "NOTICE", "2026-11-30 12:00:00", null);

    // When
    ResultActions result = postChecklist(김철수(), watchId, titleBody("서류 확인"));

    // Then
    result.andExpect(status().isCreated()).andExpect(jsonPath("$.data.title").value("서류 확인"));
    assertThat(itemCount(watchId)).isEqualTo(1);
  }

  // 10
  @ParameterizedTest(name = "{displayName} ({0})")
  @DisplayName("[10] 헤더가 없거나 토큰이 잘못되면 401이고 행이 없다")
  @NullSource
  @ValueSource(strings = {"Bearer not-a-valid-token"})
  void 인증이_없거나_잘못되면_401을_준다(String authorization) throws Exception {
    // Given 찜 하나
    long watchId = insertBidWatch(COMPANY_A, MAIN, KIM);

    // When
    ResultActions result = postChecklist(authorization, watchId, titleBody("서류 확인"));

    // Then
    result.andExpect(status().isUnauthorized());
    assertThat(itemCount(watchId)).isZero();
  }
}
