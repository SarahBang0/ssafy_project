package com.ssafy.bidalarm.watch.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-WATCH-02.1 메모 {@code PATCH /api/watches/{bidNo}/memo}·{@code
 * /api/watches/pre-specs/{preSpecNo}/memo}. 정리·2000자·삭제·404 (케이스 1~14). 두 경로는 한 서비스를 쓰므로 같은 기대를
 * {@link Target}으로 두 번 돌린다.
 */
class WatchMemoTest extends WatchApiTestBase {

  /** 메모를 바꾸는 두 경로. 9001의 찜은 공고 MAIN, 사전규격 PRE_SPEC. */
  enum Target {
    BID_PATH,
    PRE_SPEC_PATH
  }

  private static final String TOO_LONG_MESSAGE = "메모는 2000자까지 쓸 수 있어요";
  private static final String EMOJI = "😀"; // 코드포인트 1개, UTF-16 2칸

  // ───────── 도우미 ─────────

  private static String knownNo(Target target) {
    return target == Target.BID_PATH ? MAIN : PRE_SPEC;
  }

  /** 9001이 찜한 해당 경로의 행을 만들고 id를 돌려준다. */
  private long seedWatch(Target target, long createdBy, String memo) {
    return target == Target.BID_PATH
        ? insertBidWatch(COMPANY_A, MAIN, createdBy, "NOTICE", null, memo)
        : insertPreSpecWatch(COMPANY_A, PRE_SPEC, createdBy, memo);
  }

  private ResultActions patch(Target target, String authorization, String no, String body)
      throws Exception {
    return target == Target.BID_PATH
        ? patchBidMemo(authorization, no, body)
        : patchPreSpecMemo(authorization, no, body);
  }

  /** {"memo": …} 본문. memo가 null이면 {"memo":null}. */
  private String memoBody(String memo) throws Exception {
    Map<String, Object> map = new HashMap<>();
    map.put("memo", memo);
    return objectMapper.writeValueAsString(map);
  }

  private String memoOf(long watchId) {
    return (String) watchRow(watchId).get("MEMO");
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

  /** 두 경로 × 값. */
  private static Stream<Arguments> bothTargets(Object... values) {
    return Stream.of(Target.values())
        .flatMap(target -> Stream.of(values).map(value -> Arguments.of(target, value)));
  }

  // ───────── 1~2 정상 ─────────

  // 1
  @Test
  @DisplayName("[1] 공고 찜 메모를 바꾸면 200 { watchId, memo }이고 DB memo가 바뀌고 updated_by가 요청 회원이다")
  void 공고_찜_메모를_바꾸면_200과_watchId_memo를_준다() throws Exception {
    // Given 이영희가 찜한 공고 (updated_by가 바뀌는지 보이게)
    long watchId = insertBidWatch(COMPANY_A, MAIN, LEE, "NOTICE", null, "예전 메모");

    // When 김철수가 PATCH
    ResultActions result = patchBidMemo(김철수(), MAIN, memoBody("제안서 12/2"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.watchId").value(watchId))
        .andExpect(jsonPath("$.data.memo").value("제안서 12/2"));
    Map<String, Object> row = watchRow(watchId);
    assertThat(row.get("MEMO")).isEqualTo("제안서 12/2");
    assertThat(asLong(row.get("UPDATED_BY"))).isEqualTo(KIM);
  }

  // 2
  @Test
  @DisplayName("[2] 사전규격 찜 메모를 바꾸면 200이고 사전규격 행만 바뀌고 공고 찜 메모는 그대로다")
  void 사전규격_찜_메모는_사전규격_행만_바꾼다() throws Exception {
    // Given 같은 회사의 공고 찜과 사전규격 찜이 각각 메모를 가짐
    long bidWatchId = insertBidWatch(COMPANY_A, MAIN, KIM, "NOTICE", null, "공고 메모");
    long preSpecWatchId = insertPreSpecWatch(COMPANY_A, PRE_SPEC, LEE, "사전규격 옛 메모");
    Map<String, Object> bidBefore = watchRow(bidWatchId);

    // When 김철수가 사전규격 경로로 PATCH
    ResultActions result = patchPreSpecMemo(김철수(), PRE_SPEC, memoBody("규격 검토"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.watchId").value(preSpecWatchId))
        .andExpect(jsonPath("$.data.memo").value("규격 검토"));
    Map<String, Object> preSpecRow = watchRow(preSpecWatchId);
    assertThat(preSpecRow.get("MEMO")).isEqualTo("규격 검토");
    assertThat(asLong(preSpecRow.get("UPDATED_BY"))).isEqualTo(KIM);
    assertThat(watchRow(bidWatchId)).isEqualTo(bidBefore);
  }

  // ───────── 3~5 정리·삭제·길이 경계 ─────────

  // 3
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[3] 앞뒤 공백(전각 공백·줄바꿈 포함)은 지우고 안의 줄바꿈은 그대로 저장한다")
  @MethodSource("trimCases")
  void 앞뒤_공백은_지우고_안의_줄바꿈은_유지한다(Target target, String input, String expected) throws Exception {
    // Given 김철수가 찜한 건
    long watchId = seedWatch(target, KIM, null);

    // When
    ResultActions result = patch(target, 김철수(), knownNo(target), memoBody(input));

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.memo").value(expected));
    assertThat(memoOf(watchId)).isEqualTo(expected);
  }

  static Stream<Arguments> trimCases() {
    return Stream.of(Target.values())
        .flatMap(
            t -> Stream.of(Arguments.of(t, "　메모\n", "메모"), Arguments.of(t, "줄1\n줄2", "줄1\n줄2")));
  }

  // 4
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[4] memo가 null·빈 문자열·공백·전각 공백·줄바꿈뿐이면 메모를 지워 200 memo null, DB NULL이다")
  @MethodSource("blankMemos")
  void 비어_있는_메모는_메모를_지운다(Target target, String blank) throws Exception {
    // Given 메모가 있는 찜
    long watchId = seedWatch(target, KIM, "지워질 메모");

    // When
    ResultActions result = patch(target, 김철수(), knownNo(target), memoBody(blank));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.watchId").value(watchId))
        .andExpect(jsonPath("$.data.memo").value(org.hamcrest.Matchers.nullValue()));
    assertThat(watchRow(watchId).get("MEMO")).isNull();
  }

  static Stream<Arguments> blankMemos() {
    return bothTargets(null, "", "   ", "　", "\n\n");
  }

  // 5
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[5] 앞뒤 공백을 지운 뒤 2000자(코드포인트)까지는 그대로 저장한다")
  @MethodSource("maxLengthMemos")
  void 이천자까지는_저장한다(Target target, String input) throws Exception {
    // Given 김철수가 찜한 건
    long watchId = seedWatch(target, KIM, null);
    String expected = input.strip();
    assertThat(expected.codePointCount(0, expected.length())).isEqualTo(2000);

    // When
    ResultActions result = patch(target, 김철수(), knownNo(target), memoBody(input));

    // Then
    result.andExpect(status().isOk()).andExpect(jsonPath("$.data.memo").value(expected));
    assertThat(memoOf(watchId)).isEqualTo(expected);
  }

  // 이모지 2000개(UTF-16 4000) 저장은 여기서 빼고 로컬 MySQL에서 확인한다 (TDD 기록 「결과」).
  // H2는 VARCHAR(2000)을 UTF-16 길이로 세어 4000을 거부하고, MySQL utf8mb4는 글자 수로 센다.
  // 이모지를 코드포인트로 세는 것은 [5-2] 찜 없는 번호 + 이모지 2000개(404)가 본다.
  static Stream<Arguments> maxLengthMemos() {
    return bothTargets("a".repeat(2000), " 　 　 " + "가".repeat(2000) + " 　 　 ");
  }

  // ───────── 6~7 400 ─────────

  // 6
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[6] 2001자(이모지 2001개 포함)면 400 INVALID_INPUT 「메모는 2000자까지 쓸 수 있어요」이고 DB는 그대로다")
  @MethodSource("tooLongMemos")
  void 이천일자는_400이고_메모는_그대로다(Target target, String input) throws Exception {
    // Given 메모가 있는 찜
    long watchId = seedWatch(target, KIM, "기존 메모");
    Map<String, Object> before = watchRow(watchId);

    // When
    ResultActions result = patch(target, 김철수(), knownNo(target), memoBody(input));

    // Then
    응답은_400_INVALID_INPUT(result);
    result.andExpect(jsonPath("$.error.message").value(TOO_LONG_MESSAGE));
    assertThat(watchRow(watchId)).isEqualTo(before);
  }

  static Stream<Arguments> tooLongMemos() {
    return bothTargets("a".repeat(2001), EMOJI.repeat(2001));
  }

  // 7
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[7] memo 키가 없거나 본문이 없거나 깨졌거나 문자열이 아니면 400 INVALID_INPUT이고 메모는 안 지워진다")
  @MethodSource("badBodies")
  void 본문이_잘못되면_400이고_메모는_그대로다(Target target, String body) throws Exception {
    // Given 메모가 있는 찜
    long watchId = seedWatch(target, KIM, "기존 메모");
    Map<String, Object> before = watchRow(watchId);

    // When
    ResultActions result = patch(target, 김철수(), knownNo(target), body);

    // Then
    응답은_400_INVALID_INPUT(result);
    assertThat(watchRow(watchId)).isEqualTo(before);
  }

  static Stream<Arguments> badBodies() {
    return bothTargets("{}", null, "{\"memo\":", "{\"memo\":123}", "{\"memo\":{}}");
  }

  // ───────── 8~9 404 ─────────

  // 8
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[8] 찜하지 않았거나 없는 번호이거나 다른 회사만 찜한 공고면 404 WATCH_NOT_FOUND이고 다른 회사 메모는 그대로다")
  @ValueSource(strings = {LEN20, ABSENT, CLOSED})
  void 찜하지_않은_공고는_404이고_다른_회사_메모는_그대로다(String bidNo) throws Exception {
    // Given 9002가 CLOSED를 메모와 함께 찜함. 9001은 아무것도 찜하지 않음
    long otherId = insertBidWatch(COMPANY_B, CLOSED, PARK, "NOTICE", null, "박민수 메모");
    Map<String, Object> otherBefore = watchRow(otherId);

    // When 9001 김철수가 PATCH
    ResultActions result = patchBidMemo(김철수(), bidNo, memoBody("침범"));

    // Then
    응답은_404_WATCH_NOT_FOUND(result);
    assertThat(watchRow(otherId)).isEqualTo(otherBefore);
    assertThat(watchCount()).isEqualTo(1);
  }

  // 9
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[9] 찜하지 않은 사전규격(있는 번호·없는 번호)이면 404 WATCH_NOT_FOUND다")
  @ValueSource(strings = {PRE_SPEC, "R26BD99999999"})
  void 찜하지_않은_사전규격은_404다(String preSpecNo) throws Exception {
    // Given 9001은 아무것도 찜하지 않음

    // When
    ResultActions result = patchPreSpecMemo(김철수(), preSpecNo, memoBody("메모"));

    // Then
    응답은_404_WATCH_NOT_FOUND(result);
    assertThat(watchCount()).isZero();
  }

  // 9
  @Test
  @DisplayName("[9] 다른 회사만 찜한 사전규격이면 404 WATCH_NOT_FOUND이고 다른 회사 메모는 그대로다")
  void 다른_회사만_찜한_사전규격은_404이고_메모는_그대로다() throws Exception {
    // Given 9002만 사전규격을 찜함
    long otherId = insertPreSpecWatch(COMPANY_B, PRE_SPEC, PARK, "박민수 메모");
    Map<String, Object> otherBefore = watchRow(otherId);

    // When 9001 김철수가 PATCH
    ResultActions result = patchPreSpecMemo(김철수(), PRE_SPEC, memoBody("침범"));

    // Then
    응답은_404_WATCH_NOT_FOUND(result);
    assertThat(watchRow(otherId)).isEqualTo(otherBefore);
  }

  // ───────── 10~11 번호 정리·400 순서 ─────────

  // 10
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[10] 소문자·앞뒤 공백 번호는 정리해 찜을 찾아 200으로 메모를 바꾼다")
  @MethodSource("sloppyNumbers")
  void 소문자와_공백이_있는_번호는_정리해서_찾는다(Target target, String raw) throws Exception {
    // Given 9001이 찜한 건
    long watchId = seedWatch(target, KIM, null);

    // When
    ResultActions result = patch(target, 김철수(), raw, memoBody("정리된 번호"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.watchId").value(watchId))
        .andExpect(jsonPath("$.data.memo").value("정리된 번호"));
    assertThat(memoOf(watchId)).isEqualTo("정리된 번호");
  }

  static Stream<Arguments> sloppyNumbers() {
    return Stream.of(
        Arguments.of(Target.BID_PATH, " r26bk01736987 "),
        Arguments.of(Target.BID_PATH, "　r26bk01736987　"),
        Arguments.of(Target.PRE_SPEC_PATH, " r26bd00271700 "),
        Arguments.of(Target.PRE_SPEC_PATH, "　r26bd00271700　"));
  }

  // 10
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[10] 공백뿐이거나 20자를 넘는 번호는 400 INVALID_INPUT이고 메모는 그대로다")
  @MethodSource("badNumbers")
  void 공백뿐이거나_스무자_넘는_번호는_400이다(Target target, String raw) throws Exception {
    // Given 9001이 찜한 건
    long watchId = seedWatch(target, KIM, "기존 메모");
    Map<String, Object> before = watchRow(watchId);

    // When
    ResultActions result = patch(target, 김철수(), raw, memoBody("새 메모"));

    // Then
    응답은_400_INVALID_INPUT(result);
    assertThat(watchRow(watchId)).isEqualTo(before);
  }

  static Stream<Arguments> badNumbers() {
    return bothTargets("   ", "　", "R".repeat(21));
  }

  // 11
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[11] 찜 없는 번호라도 메모가 2001자면 404가 아니라 400이다")
  @EnumSource(Target.class)
  void 찜_없는_번호에_너무_긴_메모는_404가_아니라_400이다(Target target) throws Exception {
    // Given 9001은 아무것도 찜하지 않음

    // When
    ResultActions result = patch(target, 김철수(), absentNo(target), memoBody("a".repeat(2001)));

    // Then
    응답은_400_INVALID_INPUT(result);
  }

  // 11
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[11] 번호가 21자면 정상 본문이어도 404가 아니라 400이다")
  @EnumSource(Target.class)
  void 번호가_스물한자면_정상_본문이어도_400이다(Target target) throws Exception {
    // Given 9001은 아무것도 찜하지 않음

    // When
    ResultActions result = patch(target, 김철수(), "R".repeat(21), memoBody("정상 메모"));

    // Then
    응답은_400_INVALID_INPUT(result);
  }

  // 5 (#304 리뷰로 더함)
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[5-2] 찜 없는 번호에 이모지 2000개면 길이 검사를 통과해 400이 아니라 404 WATCH_NOT_FOUND다")
  @EnumSource(Target.class)
  void 찜_없는_번호에_이모지_이천개는_404다(Target target) throws Exception {
    // Given 9001은 아무것도 찜하지 않음. 이모지 2000개 = 코드포인트 2000, UTF-16 4000
    // 행을 쓰지 않으니 H2 VARCHAR 길이 차이와 무관하게 「이모지 1개 = 1자」를 본다 (UTF-16으로 세면 400)

    // When
    ResultActions result = patch(target, 김철수(), absentNo(target), memoBody(EMOJI.repeat(2000)));

    // Then
    응답은_404_WATCH_NOT_FOUND(result);
  }

  private static String absentNo(Target target) {
    return target == Target.BID_PATH ? ABSENT : "R26BD99999999";
  }

  // ───────── 12 인증 ─────────

  // 12
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[12] Access 헤더가 없으면 정상 본문이든 깨진 본문이든 401이고 메모는 그대로다")
  @MethodSource("noHeaderBodies")
  void 헤더가_없으면_본문과_상관없이_401이다(Target target, String body) throws Exception {
    // Given 메모가 있는 찜
    long watchId = seedWatch(target, KIM, "기존 메모");
    Map<String, Object> before = watchRow(watchId);

    // When 헤더 없음
    ResultActions result = patch(target, null, knownNo(target), body);

    // Then
    result
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    assertThat(watchRow(watchId)).isEqualTo(before);
  }

  static Stream<Arguments> noHeaderBodies() {
    return bothTargets("{\"memo\":\"정상\"}", "{깨진 본문");
  }

  // ───────── 13~14 부수 효과·회사 단위 ─────────

  // 13
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[13] 메모를 바꿔도 단계·포기한 시각·찜한 시각·만든 회원은 그대로다")
  @EnumSource(Target.class)
  void 메모를_바꿔도_단계_포기_찜한_시각_만든_회원은_그대로다(Target target) throws Exception {
    // Given 이영희가 찜한 PREP·포기 상태의 찜
    long watchId =
        target == Target.BID_PATH
            ? insertBidWatch(COMPANY_A, MAIN, LEE, "PREP", "2026-11-30 12:00:00", "기존 메모")
            : insertPreSpecWatch(COMPANY_A, PRE_SPEC, LEE, "기존 메모");
    if (target == Target.PRE_SPEC_PATH) {
      jdbc.update(
          "UPDATE watch SET status = 'PREP', gave_up_at = '2026-11-30 12:00:00' WHERE id = ?",
          watchId);
    }
    Map<String, Object> before = watchRow(watchId);

    // When 김철수가 메모를 바꿈
    ResultActions result = patch(target, 김철수(), knownNo(target), memoBody("새 메모"));

    // Then
    result.andExpect(status().isOk());
    Map<String, Object> after = watchRow(watchId);
    assertThat(after.get("MEMO")).isEqualTo("새 메모");
    assertThat(after.get("STATUS")).isEqualTo("PREP");
    assertThat(after.get("GAVE_UP_AT")).isEqualTo(before.get("GAVE_UP_AT")).isNotNull();
    assertThat(after.get("CREATED_AT")).isEqualTo(before.get("CREATED_AT"));
    assertThat(after.get("CREATED_BY")).isEqualTo(before.get("CREATED_BY"));
    assertThat(asLong(after.get("CREATED_BY"))).isEqualTo(LEE);
  }

  // 14
  @ParameterizedTest(name = "{displayName} ({index})")
  @DisplayName("[14] 같은 회사의 다른 회원이 찜한 건도 메모를 바꿀 수 있고 updated_by가 요청 회원이 된다")
  @EnumSource(Target.class)
  void 같은_회사_다른_회원이_찜한_건도_메모를_바꿀_수_있다(Target target) throws Exception {
    // Given 김철수가 찜한 건
    long watchId = seedWatch(target, KIM, "김철수 메모");

    // When 이영희가 PATCH
    ResultActions result = patch(target, 이영희(), knownNo(target), memoBody("이영희 메모"));

    // Then
    result
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.watchId").value(watchId))
        .andExpect(jsonPath("$.data.memo").value("이영희 메모"));
    Map<String, Object> row = watchRow(watchId);
    assertThat(row.get("MEMO")).isEqualTo("이영희 메모");
    assertThat(asLong(row.get("CREATED_BY"))).isEqualTo(KIM);
    assertThat(asLong(row.get("UPDATED_BY"))).isEqualTo(LEE);
  }
}
