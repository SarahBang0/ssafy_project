package com.ssafy.bidalarm.company.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.bidalarm.company.dto.License;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** FR-USER-03.7 면허 정리·검사. 작은 목록을 넣고 보는 Spring·DB 없는 단위 테스트. */
class LicenseValidatorTest {

  private static final String LIST_MSG = "면허는 목록에서 골라 주세요";
  private static final String MAX_MSG = "보유 면허는 20개까지 넣을 수 있어요";

  private static final License TELECOM = new License("0036", "정보통신공사업");
  private static final License SOFTWARE = new License("1468", "소프트웨어사업자(컴퓨터관련서비스사업)");

  /** 0036·1468과 개수 규칙용 1001~1021 (파일 순서 = 이 순서). */
  private final LicenseValidator validator = new LicenseValidator(new LicenseCatalog(catalog()));

  private static List<License> catalog() {
    List<License> list = new ArrayList<>(List.of(TELECOM, SOFTWARE));
    IntStream.rangeClosed(1001, 1021).forEach(n -> list.add(new License("" + n, "면허" + n)));
    return list;
  }

  private static License named(int n) {
    return new License("" + n, "아무 이름");
  }

  private static List<License> range(int from, int to) {
    return IntStream.rangeClosed(from, to).mapToObj(LicenseValidatorTest::named).toList();
  }

  private static void assertInvalid(ThrowingCallable call, String message) {
    assertThatThrownBy(call)
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> {
              assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT);
              assertThat(e.getMessage()).isEqualTo(message);
            });
  }

  // 케이스 1
  @Test
  void 이름이_틀리거나_없어도_코드가_맞으면_목록의_이름으로_채워_통과한다() {
    List<License> result =
        validator.validate(List.of(new License("0036", "엉뚱한 이름"), new License("1468", null)));

    assertThat(result).containsExactly(TELECOM, SOFTWARE);
  }

  // 케이스 2
  @Test
  void 코드_공백을_지우고_중복은_처음_것만_남기며_null은_버리고_입력_순서를_지킨다() {
    List<License> input =
        Arrays.asList(
            new License(" 1468 ", "가"),
            null,
            new License("0036", "나"),
            new License("1468", "다"),
            new License("\t0036 ", "라"),
            new License(" 1001", "마"));

    List<License> result = validator.validate(input);

    assertThat(result).containsExactly(SOFTWARE, TELECOM, new License("1001", "면허1001"));
  }

  // 케이스 3 (값 4개)
  @ParameterizedTest
  @ValueSource(strings = {"0000", "36", "", "   "})
  void 목록에_없는_코드는_맞는_코드와_함께_보내도_400이다(String code) {
    List<License> input = List.of(new License("0036", null), new License(code, null));

    assertInvalid(() -> validator.validate(input), LIST_MSG);
  }

  // 케이스 4
  @Test
  void 코드가_없는_원소는_400이다() {
    List<License> input = List.of(new License("0036", null), new License(null, "이름만"));

    assertInvalid(() -> validator.validate(input), LIST_MSG);
  }

  // 케이스 5
  @Test
  void 중복을_빼고_20개면_원소가_21개여도_통과한다() {
    List<License> input = new ArrayList<>(range(1001, 1020));
    input.add(named(1001));

    List<License> result = validator.validate(input);

    assertThat(input).hasSize(21);
    assertThat(result).hasSize(20);
    assertThat(result.get(0)).isEqualTo(new License("1001", "면허1001"));
    assertThat(result.get(19)).isEqualTo(new License("1020", "면허1020"));
  }

  // 케이스 6
  @Test
  void 서로_다른_면허가_21개면_400이다() {
    List<License> input = range(1001, 1021);

    assertInvalid(() -> validator.validate(input), MAX_MSG);
  }

  // 케이스 7
  @Test
  void 목록에_없는_코드가_21개와_함께_오면_목록_문구가_먼저다() {
    List<License> input = new ArrayList<>(range(1001, 1021));
    input.add(new License("9999", null));

    assertInvalid(() -> validator.validate(input), LIST_MSG);
  }

  // 케이스 8
  @Test
  void 면허가_null이면_빈_목록이다() {
    assertThat(validator.validate(null)).isEmpty();
  }

  // 케이스 8
  @Test
  void 면허가_빈_목록이면_빈_목록이다() {
    assertThat(validator.validate(List.of())).isNotNull().isEmpty();
  }
}
