package com.ssafy.bidalarm.plan.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.NullNode;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/** FR-PLAN-06.1 담을 제목 목록 정리·검증 (순수 로직). */
class ChecklistTitleBatchTest {

  private static final ObjectMapper MAPPER = new ObjectMapper();

  private static JsonNode array(String... titles) {
    var arr = JsonNodeFactory.instance.arrayNode();
    for (String t : titles) {
      arr.add(t);
    }
    return arr;
  }

  private static JsonNode json(String raw) throws Exception {
    return MAPPER.readTree(raw);
  }

  private static String repeat(String s, int n) {
    return s.repeat(n);
  }

  private static void assertInvalid(JsonNode node) {
    assertThatThrownBy(() -> ChecklistTitleBatch.from(node))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.INVALID_INPUT);
  }

  private static JsonNode distinct(int n) {
    return array(IntStream.rangeClosed(1, n).mapToObj(i -> "제목" + i).toArray(String[]::new));
  }

  // 1
  @Test
  void 앞뒤_공백과_전각공백을_뗀_제목이_순서대로_나온다() {
    ChecklistTitleBatch batch = ChecklistTitleBatch.from(array("서류 준비", "  면허 확인　"));

    assertThat(batch.titles()).containsExactly("서류 준비", "면허 확인");
    assertThat(batch.skippedInRequest()).isZero();
  }

  // 2
  @Test
  void 안쪽_공백과_줄바꿈은_그대로_둔다() {
    ChecklistTitleBatch batch = ChecklistTitleBatch.from(array("가  나\n다"));

    assertThat(batch.titles()).containsExactly("가  나\n다");
  }

  // 3
  @Test
  void 정확히_100자_제목은_통과한다() {
    String title = repeat("가", 100);

    assertThat(ChecklistTitleBatch.from(array(title)).titles()).containsExactly(title);
  }

  @Test
  void 공백을_떼면_100자인_제목은_통과한다() {
    String core = repeat("가", 100);

    assertThat(ChecklistTitleBatch.from(array(" " + core + " ")).titles()).containsExactly(core);
  }

  @Test
  void 제목이_101자면_거절된다() {
    assertInvalid(array(repeat("가", 101)));
  }

  // 4
  @ParameterizedTest
  @ValueSource(strings = {"", "   ", "　"})
  void 정상_제목_사이에_빈_제목이_하나라도_있으면_거절된다(String blank) {
    assertInvalid(array("서류 준비", blank, "면허 확인"));
  }

  // 5
  @Test
  void 서로_다른_20개는_통과한다() {
    assertThat(ChecklistTitleBatch.from(distinct(20)).titles()).hasSize(20);
  }

  @Test
  void 서로_다른_21개는_거절된다() {
    assertInvalid(distinct(21));
  }

  @Test
  void 빈_목록은_거절된다() {
    assertInvalid(array());
  }

  @Test
  void 같은_제목이_섞인_21개는_빼면_20개_이하여도_거절된다() {
    String[] titles =
        Stream.concat(IntStream.rangeClosed(1, 20).mapToObj(i -> "제목" + i), Stream.of("제목1"))
            .collect(Collectors.toList())
            .toArray(String[]::new);

    assertInvalid(array(titles));
  }

  // 6
  static Stream<Arguments> 잘못된_원소와_잘못된_목록() throws Exception {
    return Stream.of(
        Arguments.of("원소가 숫자", json("[\"가\", 1]")),
        Arguments.of("원소가 null", json("[\"가\", null]")),
        Arguments.of("원소가 객체", json("[\"가\", {\"a\":1}]")),
        Arguments.of("titles 키 없음", null),
        Arguments.of("NullNode", NullNode.getInstance()),
        Arguments.of("문자열", json("\"가\"")),
        Arguments.of("객체", json("{\"a\":1}")));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("잘못된_원소와_잘못된_목록")
  void 문자열_배열이_아니면_거절된다(String 이름, JsonNode node) {
    assertInvalid(node);
  }

  // 7
  @Test
  void 같은_제목은_처음_것만_남기고_건너뛴_수를_센다() {
    ChecklistTitleBatch batch = ChecklistTitleBatch.from(array("A", " A ", "a", "A"));

    assertThat(batch.titles()).containsExactly("A", "a");
    assertThat(batch.skippedInRequest()).isEqualTo(2);
  }

  // 8
  @Test
  void 빈_값_검사가_같은_제목_빼기보다_먼저다() {
    assertInvalid(array("A", "A", ""));
  }
}
