package com.ssafy.bidalarm.watch.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FR-PLAN-06.3 담기 API {@code POST /api/watches/{bidNo}/checklist}·{@code
 * /api/watches/pre-specs/{preSpecNo}/checklist}. 두 경로는 한 서비스를 쓰므로 같은 기대를 {@link Target}으로 두 번 돌린다
 * (케이스 1~10).
 */
class ChecklistBatchApiTest extends WatchApiTestBase {

  enum Target {
    BID_PATH,
    PRE_SPEC_PATH
  }

  /** 탈퇴(INACTIVE) 회원. 9001 소속. */
  private static final long GONE = 9103L;

  @AfterEach
  void removeGoneMember() {
    jdbc.update("DELETE FROM member WHERE id = ?", GONE);
  }

  // ───────── 도우미 ─────────

  private static String knownNo(Target target) {
    return target == Target.BID_PATH ? MAIN : PRE_SPEC;
  }

  private static String absentNo(Target target) {
    return target == Target.BID_PATH ? ABSENT : PRE_SPEC_ABSENT;
  }

  private long seedWatch(Target target, long companyId, long createdBy) {
    return target == Target.BID_PATH
        ? insertBidWatch(companyId, MAIN, createdBy)
        : insertPreSpecWatch(companyId, PRE_SPEC, createdBy);
  }

  /** 기본 4개(서류 확인·제안서·가격 결정·투찰)가 든 찜. */
  private long seedWatchWithDefaults(Target target, long companyId, long createdBy) {
    long watchId = seedWatch(target, companyId, createdBy);
    insertChecklistItem(watchId, "서류 확인", 1);
    insertChecklistItem(watchId, "제안서", 2);
    insertChecklistItem(watchId, "가격 결정", 3);
    insertChecklistItem(watchId, "투찰", 4);
    return watchId;
  }

  private ResultActions batch(Target target, String authorization, String no, String body)
      throws Exception {
    MockHttpServletRequestBuilder request =
        target == Target.BID_PATH
            ? post("/api/watches/{bidNo}/checklist", no)
            : post("/api/watches/pre-specs/{preSpecNo}/checklist", no);
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    if (body != null) {
      request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
    return mockMvc.perform(request);
  }

  private int itemCount(long watchId) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM plan_checklist_item WHERE watch_id = ?", Integer.class, watchId);
  }

  private void 응답은_400_INVALID_INPUT(ResultActions r) throws Exception {
    r.andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }

  private void 응답은_404_WATCH_NOT_FOUND(ResultActions r) throws Exception {
    r.andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("WATCH_NOT_FOUND"));
  }

  private static Stream<Arguments> bothTargets(Object... values) {
    return Stream.of(Target.values())
        .flatMap(target -> Stream.of(values).map(value -> Arguments.of(target, value)));
  }

  // ───────── 1~2 정상 ─────────

  // 1
  @Test
  @DisplayName("[1] 공고 찜에 담으면 200 { added 1, skipped 1, items [새 항목 하나] }이고 맨 뒤 번호 5가 붙는다")
  void 공고_찜에_담으면_새_제목만_맨_뒤_번호로_들어간다() throws Exception {
    // Given 기본 4개가 든 공고 찜
    long watchId = seedWatchWithDefaults(Target.BID_PATH, COMPANY_A, KIM);

    // When 새 제목 하나와 이미 있는 제목 하나
    ResultActions result =
        batch(Target.BID_PATH, 김철수(), MAIN, "{\"titles\":[\"면허 확인\",\"서류 확인\"]}");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.added").value(1))
        .andExpect(jsonPath("$.data.skipped").value(1))
        .andExpect(jsonPath("$.data.items.length()").value(1))
        .andExpect(jsonPath("$.data.items[0].itemId").isNumber())
        .andExpect(jsonPath("$.data.items[0].title").value("면허 확인"))
        .andExpect(jsonPath("$.data.items[0].done").value(false))
        .andExpect(jsonPath("$.data.items[0].sortOrder").value(5));
    assertThat(itemCount(watchId)).isEqualTo(5);
  }

  // 2
  @Test
  @DisplayName("[2] 사전규격 찜에 2개를 담으면 200 added 2이다")
  void 사전규격_찜에_담으면_added가_2다() throws Exception {
    // Given 기본 4개가 든 사전규격 찜
    long watchId = seedWatchWithDefaults(Target.PRE_SPEC_PATH, COMPANY_A, KIM);

    // When
    ResultActions result =
        batch(Target.PRE_SPEC_PATH, 김철수(), PRE_SPEC, "{\"titles\":[\"면허 확인\",\"보증서\"]}");

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.added").value(2));
    assertThat(itemCount(watchId)).isEqualTo(6);
  }

  // ───────── 3~4 400 본문 ─────────

  // 3
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[3] 본문 없음·깨진 JSON·titles 없음·null·배열 아님이면 400 INVALID_INPUT이고 항목 수는 그대로다")
  @MethodSource("badBodies")
  void 본문이_잘못되면_400이고_항목은_그대로다(Target target, String body) throws Exception {
    // Given 기본 4개가 든 찜
    long watchId = seedWatchWithDefaults(target, COMPANY_A, KIM);

    // When
    ResultActions result = batch(target, 김철수(), knownNo(target), body);

    // Then
    응답은_400_INVALID_INPUT(result);
    assertThat(itemCount(watchId)).isEqualTo(4);
  }

  static Stream<Arguments> badBodies() {
    return Stream.of(Target.values())
        .flatMap(
            t ->
                Stream.of(null, "{\"titles\":", "{}", "{\"titles\":null}", "{\"titles\":\"면허\"}")
                    .map(body -> Arguments.of(t, body)));
  }

  // 4
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[4] 제목 하나가 빈 값이면 400이고 정상 제목도 하나도 안 들어간다")
  @EnumSource(Target.class)
  void 빈_제목이_섞이면_400이고_하나도_안_들어간다(Target target) throws Exception {
    // Given 기본 4개가 든 찜
    long watchId = seedWatchWithDefaults(target, COMPANY_A, KIM);

    // When
    ResultActions result = batch(target, 김철수(), knownNo(target), "{\"titles\":[\"면허\",\"\"]}");

    // Then
    응답은_400_INVALID_INPUT(result);
    assertThat(itemCount(watchId)).isEqualTo(4);
  }

  // ───────── 5 번호 경계 ─────────

  // 5
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[5] 소문자·앞뒤 공백 번호는 정리해 그 찜에 담고 200이다")
  @MethodSource("sloppyNumbers")
  void 소문자와_공백이_있는_번호는_정리해서_담는다(Target target, String raw) throws Exception {
    // Given 찜한 건
    long watchId = seedWatchWithDefaults(target, COMPANY_A, KIM);

    // When
    ResultActions result = batch(target, 김철수(), raw, "{\"titles\":[\"면허 확인\"]}");

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.added").value(1));
    assertThat(itemCount(watchId)).isEqualTo(5);
  }

  static Stream<Arguments> sloppyNumbers() {
    return Stream.of(
        Arguments.of(Target.BID_PATH, " r26bk01736987 "),
        Arguments.of(Target.PRE_SPEC_PATH, " r26bd00271700 "));
  }

  // 5
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[5] 공백뿐이거나 21자 번호는 400 INVALID_INPUT이고 항목은 그대로다")
  @MethodSource("badNumbers")
  void 공백뿐이거나_스물한자_번호는_400이다(Target target, String raw) throws Exception {
    // Given 찜한 건
    long watchId = seedWatchWithDefaults(target, COMPANY_A, KIM);

    // When
    ResultActions result = batch(target, 김철수(), raw, "{\"titles\":[\"면허 확인\"]}");

    // Then
    응답은_400_INVALID_INPUT(result);
    assertThat(itemCount(watchId)).isEqualTo(4);
  }

  static Stream<Arguments> badNumbers() {
    return bothTargets("   ", "R".repeat(21));
  }

  // ───────── 6~7 404·같은 회사 ─────────

  // 6
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[6] 찜하지 않은 번호이면 404 WATCH_NOT_FOUND이고 항목은 안 생긴다")
  @EnumSource(Target.class)
  void 찜하지_않은_번호는_404다(Target target) throws Exception {
    // Given 9001은 아무것도 찜하지 않음

    // When
    ResultActions result = batch(target, 김철수(), absentNo(target), "{\"titles\":[\"면허 확인\"]}");

    // Then
    응답은_404_WATCH_NOT_FOUND(result);
    assertThat(checklistCount()).isZero();
  }

  // 6
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[6] 다른 회사만 찜한 건이면 404 WATCH_NOT_FOUND이고 다른 회사 체크리스트는 그대로다")
  @EnumSource(Target.class)
  void 다른_회사만_찜한_건은_404이고_다른_회사_항목은_그대로다(Target target) throws Exception {
    // Given 9002만 찜함 (기본 4개)
    long otherWatchId = seedWatchWithDefaults(target, COMPANY_B, PARK);

    // When 9001 김철수가 담기
    ResultActions result = batch(target, 김철수(), knownNo(target), "{\"titles\":[\"면허 확인\"]}");

    // Then
    응답은_404_WATCH_NOT_FOUND(result);
    assertThat(itemCount(otherWatchId)).isEqualTo(4);
    assertThat(checklistCount()).isEqualTo(4);
  }

  // 7
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[7] 같은 회사 다른 회원이 찜한 건도 담긴다")
  @EnumSource(Target.class)
  void 같은_회사_다른_회원이_찜한_건도_담긴다(Target target) throws Exception {
    // Given 김철수가 찜한 건
    long watchId = seedWatchWithDefaults(target, COMPANY_A, KIM);

    // When 이영희가 담기
    ResultActions result = batch(target, 이영희(), knownNo(target), "{\"titles\":[\"면허 확인\"]}");

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.added").value(1));
    assertThat(itemCount(watchId)).isEqualTo(5);
  }

  // ───────── 8~9 인증 ─────────

  // 8
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[8] Access 헤더가 없으면 정상 본문이든 깨진 본문이든 401이고 항목은 그대로다")
  @MethodSource("noHeaderBodies")
  void 헤더가_없으면_본문과_상관없이_401이다(Target target, String body) throws Exception {
    // Given 기본 4개가 든 찜
    long watchId = seedWatchWithDefaults(target, COMPANY_A, KIM);

    // When 헤더 없음
    ResultActions result = batch(target, null, knownNo(target), body);

    // Then
    result
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    assertThat(itemCount(watchId)).isEqualTo(4);
  }

  static Stream<Arguments> noHeaderBodies() {
    return bothTargets("{\"titles\":[\"면허 확인\"]}", "{깨진 본문");
  }

  // 9
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[9] 탈퇴한 회원의 남은 Access는 401이고 항목은 그대로다")
  @EnumSource(Target.class)
  void 탈퇴한_회원의_Access는_401이다(Target target) throws Exception {
    // Given 회원 GONE은 INACTIVE, 찜은 정상
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, 'watch-gone@a.com', 'unused-hash', '김탈퇴', 'MEMBER', 'INACTIVE')",
        GONE,
        COMPANY_A);
    long watchId = seedWatchWithDefaults(target, COMPANY_A, KIM);

    // When
    ResultActions result =
        batch(
            target, bearer(GONE, COMPANY_A, "MEMBER"), knownNo(target), "{\"titles\":[\"면허 확인\"]}");

    // Then
    result
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    assertThat(itemCount(watchId)).isEqualTo(4);
  }

  // ───────── 10 검사 순서 ─────────

  // 10
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[10] 찜 안 한 번호라도 titles가 빈 배열이면 404가 아니라 400 INVALID_INPUT이다")
  @EnumSource(Target.class)
  void 찜_없는_번호에_빈_목록은_404가_아니라_400이다(Target target) throws Exception {
    // Given 9001은 아무것도 찜하지 않음

    // When
    ResultActions result = batch(target, 김철수(), absentNo(target), "{\"titles\":[]}");

    // Then
    응답은_400_INVALID_INPUT(result);
  }
}
