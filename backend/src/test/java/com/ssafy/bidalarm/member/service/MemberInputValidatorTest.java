package com.ssafy.bidalarm.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.SignupInput;
import jakarta.validation.Validation;
import java.util.Locale;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** FR-USER-01.1 입력 검증 규칙. Spring·DB 없는 순수 단위 테스트. */
class MemberInputValidatorTest {

  private static final String EMAIL_MSG = "이메일 형식이 올바르지 않아요";
  private static final String PASSWORD_MSG = "비밀번호는 8~64자, 영문과 숫자를 포함해야 해요";
  private static final String NAME_MSG = "이름은 1~50자로 입력해 주세요";
  private static final String COMPANY_MSG = "회사명은 1~100자로 입력해 주세요";
  private static final String EMOJI = new String(Character.toChars(0x1F600));

  private final MemberInputValidator validator =
      new MemberInputValidator(Validation.buildDefaultValidatorFactory().getValidator());

  /** 정규화 뒤 길이가 total인, @Email을 통과하는 이메일. */
  private static String emailOfLength(int total) {
    int domainLen = total - 2; // "a@" 제외
    return "a@" + "b".repeat(63) + "." + "c".repeat(domainLen - 64);
  }

  private void assertInvalid(Runnable action, String message) {
    assertThatThrownBy(action::run)
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> {
              assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT);
              assertThat(e.getMessage()).isEqualTo(message);
            });
  }

  // 1
  @ParameterizedTest
  @ValueSource(strings = {" A@B.com ", "a@b"})
  void 이메일_앞뒤_공백을_없애고_소문자로_바꿔_통과시킨다(String raw) {
    // Given 정상 이메일
    // When
    String result = validator.normalizeEmail(raw);

    // Then
    assertThat(result).isEqualTo(raw.trim().toLowerCase(Locale.ROOT));
  }

  // 1 보강 (#212 리뷰): 이름·회사명처럼 전각 공백(U+3000)도 앞뒤에서 뺀다
  @Test
  void 이메일_앞뒤_전각_공백도_없앤다() {
    // Given 앞뒤에 전각 공백이 붙은 이메일
    // When
    String result = validator.normalizeEmail("　A@B.com　");

    // Then
    assertThat(result).isEqualTo("a@b.com");
  }

  // 1
  @Test
  void 정규화_뒤_100자_이메일은_통과한다() {
    // Given
    String raw = " " + emailOfLength(100).toUpperCase(Locale.ROOT) + " ";

    // When
    String result = validator.normalizeEmail(raw);

    // Then
    assertThat(result).hasSize(100).isEqualTo(emailOfLength(100));
  }

  // 2
  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"", "   ", "abc", "a@"})
  void 이메일이_비었거나_형식이_틀리면_400_이메일_메시지다(String raw) {
    // Given 틀린 이메일
    // When / Then
    assertInvalid(() -> validator.normalizeEmail(raw), EMAIL_MSG);
  }

  // 2
  @Test
  void 정규화_뒤_101자_이메일은_400_이메일_메시지다() {
    // Given
    String raw = " " + emailOfLength(101) + " ";

    // When / Then
    assertInvalid(() -> validator.normalizeEmail(raw), EMAIL_MSG);
  }

  static Stream<String> 통과하는_비밀번호() {
    return Stream.of(
        "abcd1234", "a1" + "b".repeat(62), "abc 1234", "Passw0rd!@#$%^&*()", " abc1234 ");
  }

  // 3
  @ParameterizedTest
  @MethodSource("통과하는_비밀번호")
  void 비밀번호는_8에서_64자_영문_숫자_포함이면_그대로_통과한다(String raw) {
    // Given 정상 비밀번호
    // When
    String result = validator.validatePassword(raw);

    // Then 앞뒤 공백도 자르지 않고 그대로
    assertThat(result).isEqualTo(raw);
  }

  static Stream<String> 틀린_비밀번호() {
    return Stream.of(
        null,
        "abc1234",
        "a1" + "b".repeat(63),
        "12345678",
        "abcdefgh",
        "abcd1234한글",
        "abcd1234" + EMOJI,
        "abc\t1234",
        "abc\n1234",
        "abcd1234\u007F");
  }

  // 4
  @ParameterizedTest
  @MethodSource("틀린_비밀번호")
  void 비밀번호가_규칙에_어긋나면_400_비밀번호_메시지다(String raw) {
    // Given 틀린 비밀번호
    // When / Then
    assertInvalid(() -> validator.validatePassword(raw), PASSWORD_MSG);
  }

  // 5
  @Test
  void 이름_앞뒤_공백과_전각_공백을_없앤다() {
    // Given
    // When
    String result = validator.normalizeName("　홍길동 ");

    // Then
    assertThat(result).isEqualTo("홍길동");
  }

  // 5
  @Test
  void 이름_한글_50자는_통과한다() {
    // Given
    String raw = "가".repeat(50);

    // When / Then
    assertThat(validator.normalizeName(raw)).isEqualTo(raw);
  }

  // 5
  @Test
  void 이름_이모지_50개는_50자로_세어_통과한다() {
    // Given
    String raw = EMOJI.repeat(50);

    // When / Then
    assertThat(validator.normalizeName(raw)).isEqualTo(raw);
  }

  static Stream<String> 틀린_이름() {
    return Stream.of(null, "", "　　", "가".repeat(51), EMOJI.repeat(51));
  }

  // 6
  @ParameterizedTest
  @MethodSource("틀린_이름")
  void 이름이_비었거나_50자를_넘으면_400_이름_메시지다(String raw) {
    // Given 틀린 이름
    // When / Then
    assertInvalid(() -> validator.normalizeName(raw), NAME_MSG);
  }

  // 7
  @Test
  void 회사명_앞뒤_공백을_없앤다() {
    // Given
    // When
    String result = validator.normalizeCompanyName(" 가나다건설 ");

    // Then
    assertThat(result).isEqualTo("가나다건설");
  }

  // 7
  @Test
  void 회사명_100자는_통과한다() {
    // Given
    String raw = "가".repeat(100);

    // When / Then
    assertThat(validator.normalizeCompanyName(raw)).isEqualTo(raw);
  }

  static Stream<String> 틀린_회사명() {
    return Stream.of(null, "", "   ", "가".repeat(101));
  }

  // 8
  @ParameterizedTest
  @MethodSource("틀린_회사명")
  void 회사명이_비었거나_100자를_넘으면_400_회사명_메시지다(String raw) {
    // Given 틀린 회사명
    // When / Then
    assertInvalid(() -> validator.normalizeCompanyName(raw), COMPANY_MSG);
  }

  // 9
  @Test
  void 가입_4칸이_모두_정상이면_정규화된_값을_돌려준다() {
    // Given
    // When
    SignupInput result = validator.validateSignup(" A@B.com ", " abc1234 ", "　홍길동 ", " 가나다건설 ");

    // Then
    assertThat(result).isEqualTo(new SignupInput("a@b.com", " abc1234 ", "홍길동", "가나다건설"));
  }

  static Stream<Arguments> 여러_칸이_틀린_가입() {
    return Stream.of(
        Arguments.of("이메일·비밀번호", "abc", "short", "홍길동", "가나다건설", EMAIL_MSG),
        Arguments.of("비밀번호·이름·회사명", "a@b.com", "short", "", "", PASSWORD_MSG),
        Arguments.of("이름·회사명", "a@b.com", "abcd1234", "", "", NAME_MSG));
  }

  // 9
  @ParameterizedTest(name = "{0}")
  @MethodSource("여러_칸이_틀린_가입")
  void 여러_칸이_틀리면_이메일_비밀번호_이름_회사명_순서로_첫_메시지_하나만_낸다(
      String 상황, String email, String password, String name, String company, String message) {
    // Given 여러 칸이 틀린 입력
    // When / Then
    assertInvalid(() -> validator.validateSignup(email, password, name, company), message);
  }
}
