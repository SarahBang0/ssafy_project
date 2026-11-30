package com.ssafy.bidalarm.global.parse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import java.time.LocalDateTime;
import java.util.TimeZone;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class G2bValuesTest {

  private final TimeZone originalTimeZone = TimeZone.getDefault();

  @AfterEach
  void 기본_시간대를_되돌린다() {
    TimeZone.setDefault(originalTimeZone);
  }

  // 1 정상 문자열
  @ParameterizedTest
  @org.junit.jupiter.params.provider.CsvSource(
      delimiter = '|',
      ignoreLeadingAndTrailingWhitespace = false,
      value = {" 폐기물 처리 |폐기물 처리", "행사관리 및 기타 사업 지원서비스 |행사관리 및 기타 사업 지원서비스", " K-지하고속도로|K-지하고속도로"})
  void 문자열_앞뒤_공백은_제거된다(String raw, String expected) {
    assertThat(G2bValues.text(raw)).isEqualTo(expected);
  }

  // 2 경계 문자열
  @ParameterizedTest
  @ValueSource(strings = {"ICT 서비스", "a  b"})
  void 문자열_중간_공백은_그대로_유지된다(String raw) {
    assertThat(G2bValues.text(raw)).isEqualTo(raw);
  }

  // 3 경계 문자열
  @ParameterizedTest
  @ValueSource(strings = {"", "  ", "\t\n", "　"})
  @NullSource
  void 빈_문자열은_null이_된다(String raw) {
    assertThat(G2bValues.text(raw)).isNull();
  }

  // 4 경계 문자열
  @Test
  void 전각_공백과_개행도_앞뒤에서_제거된다() {
    assertThat(G2bValues.text("　공고명\n")).isEqualTo("공고명");
  }

  // 5 정상 금액
  @ParameterizedTest
  @MethodSource("정상_금액")
  void 숫자_문자열은_long_금액으로_변환된다(String raw, Long expected) {
    assertThat(G2bValues.amount(raw)).isEqualTo(expected);
  }

  static Stream<Arguments> 정상_금액() {
    return Stream.of(
        Arguments.of("1401818182", 1401818182L),
        Arguments.of(" 77663000 ", 77663000L),
        Arguments.of("1", 1L),
        Arguments.of("0", 0L),
        Arguments.of("007", 7L));
  }

  // 6 예외 금액
  @ParameterizedTest
  @ValueSource(strings = {"", "abc", "1000.5", "-5", "1,000", "+100", "99999999999999999999"})
  @NullSource
  void 금액으로_볼_수_없는_값은_null이_된다(String raw) {
    assertThat(G2bValues.amount(raw)).isNull();
  }

  // 7 정상 날짜
  @ParameterizedTest
  @MethodSource("정상_날짜")
  void 날짜_문자열은_LocalDateTime으로_변환된다(String raw, LocalDateTime expected) {
    assertThat(G2bValues.dateTime(raw)).isEqualTo(expected);
  }

  static Stream<Arguments> 정상_날짜() {
    return Stream.of(
        Arguments.of("2026-10-20 10:00:00", LocalDateTime.of(2026, 10, 20, 10, 0, 0)),
        Arguments.of("2026-10-21 18:00", LocalDateTime.of(2026, 10, 21, 18, 0, 0)),
        Arguments.of(" 2026-10-20 10:00:00 ", LocalDateTime.of(2026, 10, 20, 10, 0, 0)));
  }

  // 8 예외 날짜
  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "20261020",
        "abc",
        "2026-13-40 00:00:00",
        "2026-02-30 00:00:00",
        "2026-10-20T10:00:00"
      })
  @NullSource
  void 날짜로_볼_수_없는_값은_null이_된다(String raw) {
    assertThat(G2bValues.dateTime(raw)).isNull();
  }

  // 9 경계 날짜
  @Test
  void 서버_기본_시간대가_UTC여도_입력_시각_그대로_변환된다() {
    TimeZone.setDefault(TimeZone.getTimeZone("UTC"));

    assertThat(G2bValues.dateTime("2026-10-20 10:00:00"))
        .isEqualTo(LocalDateTime.of(2026, 10, 20, 10, 0, 0));
  }

  // 10 예외 없음
  @ParameterizedTest
  @MethodSource("모든_입력")
  void 어떤_입력이어도_세_메서드는_예외를_던지지_않는다(String raw) {
    for (Function<String, Object> f :
        java.util.List.<Function<String, Object>>of(
            G2bValues::text, G2bValues::amount, G2bValues::dateTime)) {
      assertDoesNotThrow(() -> f.apply(raw));
    }
  }

  static Stream<String> 모든_입력() {
    return Stream.of(
        " 폐기물 처리 ",
        "ICT 서비스",
        "",
        "  ",
        "\t\n",
        "　",
        null,
        "1401818182",
        " 77663000 ",
        "007",
        "abc",
        "1000.5",
        "-5",
        "1,000",
        "+100",
        "99999999999999999999",
        "2026-10-20 10:00:00",
        "2026-10-21 18:00",
        "20261020",
        "2026-13-40 00:00:00",
        "2026-02-30 00:00:00",
        "2026-10-20T10:00:00");
  }
}
