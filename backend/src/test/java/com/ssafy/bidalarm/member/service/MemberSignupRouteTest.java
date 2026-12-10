package com.ssafy.bidalarm.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.dto.SignupKind;
import com.ssafy.bidalarm.member.dto.SignupRoute;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** FR-USER-07.3 가입 세 갈래 규칙 검사. Spring·DB 없는 순수 단위 테스트. */
class MemberSignupRouteTest {

  private static final String EMAIL = "hong@example.com";
  private static final String PASSWORD = "abcd1234";
  private static final String NAME = "홍길동";
  private static final String NAME_MSG = "이름은 1~50자로 입력해 주세요";
  private static final String TYPE_MSG = "회원 종류가 올바르지 않아요";
  private static final String ONE_OF_MSG = "회사명이나 초대 코드 중 하나만 입력해 주세요";
  private static final String PERSONAL_CODE_MSG = "개인 회원은 초대 코드를 쓸 수 없어요";
  private static final String COMPANY_MSG = "회사명은 1~100자로 입력해 주세요";

  private final MemberInputValidator validator =
      new MemberInputValidator(Validation.buildDefaultValidatorFactory().getValidator());

  private SignupRoute route(String name, String type, String company, String code) {
    return validator.validateSignupRoute(EMAIL, PASSWORD, name, type, company, code);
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
  @NullAndEmptySource
  @ValueSource(strings = {"COMPANY"})
  void 회원종류가_없거나_COMPANY이고_회사명만_있으면_새_회사로_가입한다(String memberType) {
    // Given 회사명만 있음
    // When
    SignupRoute result = route(NAME, memberType, " 가나다 ", null);

    // Then
    assertThat(result.kind()).isEqualTo(SignupKind.COMPANY_NEW);
    assertThat(result.companyName()).isEqualTo("가나다");
    assertThat(result.inviteCode()).isNull();
  }

  // 2
  @Test
  void COMPANY와_초대코드만_있으면_코드를_대문자로_바꿔_합류한다() {
    // Given 코드만 있음
    // When
    SignupRoute result = route(NAME, "COMPANY", null, " k7mx4qpa ");

    // Then
    assertThat(result.kind()).isEqualTo(SignupKind.COMPANY_JOIN);
    assertThat(result.inviteCode()).isEqualTo("K7MX4QPA");
    assertThat(result.companyName()).isNull();
  }

  // 3
  @Test
  void 개인이고_상호가_있으면_상호를_회사명으로_쓴다() {
    // Given 개인 + 상호
    // When
    SignupRoute result = route(NAME, "PERSONAL", " 한빛상사 ", null);

    // Then
    assertThat(result.kind()).isEqualTo(SignupKind.PERSONAL);
    assertThat(result.companyName()).isEqualTo("한빛상사");
    assertThat(result.inviteCode()).isNull();
  }

  // 4
  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"  "})
  void 개인이고_상호가_비면_이름을_회사명으로_쓴다(String company) {
    // Given 개인 + 상호 없음
    // When
    SignupRoute result = route(NAME, "PERSONAL", company, null);

    // Then
    assertThat(result.kind()).isEqualTo(SignupKind.PERSONAL);
    assertThat(result.companyName()).isEqualTo(NAME);
  }

  // 5
  @ParameterizedTest
  @ValueSource(strings = {"personal", "FOO"})
  void 알_수_없는_회원종류면_400이다(String memberType) {
    // Given 올바르지 않은 회원 종류
    // When / Then
    assertInvalid(() -> route(NAME, memberType, "가나다", null), TYPE_MSG);
  }

  // 6
  @ParameterizedTest
  @ValueSource(strings = {"none", "codeBlank", "both"})
  void COMPANY인데_회사명과_초대코드가_둘다_없거나_둘다_있으면_400이다(String kind) {
    // Given
    String company = kind.equals("both") ? "가나다" : null;
    String code = kind.equals("both") ? "K7MX4QPA" : kind.equals("codeBlank") ? "  " : null;

    // When / Then
    assertInvalid(() -> route(NAME, "COMPANY", company, code), ONE_OF_MSG);
  }

  // 6-1 정한 것 5번 단서 (12/10 지은, 07.4 때 USER-01 가입 테스트와 부딪혀 정함):
  // 회사명 칸을 보냈는데 공백뿐이고 코드가 없으면 USER-01 회사명 메시지
  @ParameterizedTest
  @ValueSource(strings = {"none", "blank"})
  void COMPANY인데_회사명이_공백뿐이고_초대코드가_없으면_회사명_메시지다(String codeKind) {
    // Given
    String code = codeKind.equals("blank") ? "  " : null;

    // When / Then
    assertInvalid(() -> route(NAME, "COMPANY", "  ", code), "회사명은 1~100자로 입력해 주세요");
  }

  // 7
  @Test
  void 개인이_초대코드를_내면_400이다() {
    // Given 개인 + 코드
    // When / Then
    assertInvalid(() -> route(NAME, "PERSONAL", null, "K7MX4QPA"), PERSONAL_CODE_MSG);
  }

  // 8
  @ParameterizedTest
  @ValueSource(strings = {"COMPANY", "PERSONAL"})
  void 회사명이나_상호가_101자면_400이다(String memberType) {
    // Given 101자
    String company = "가".repeat(101);
    assertThat(company.length()).isEqualTo(101);

    // When / Then
    assertInvalid(() -> route(NAME, memberType, company, null), COMPANY_MSG);
  }

  // 8 경계
  @ParameterizedTest
  @ValueSource(strings = {"COMPANY", "PERSONAL"})
  void 회사명이나_상호가_100자면_통과한다(String memberType) {
    // Given 100자
    String company = "가".repeat(100);
    assertThat(company.length()).isEqualTo(100);

    // When
    SignupRoute result = route(NAME, memberType, company, null);

    // Then
    assertThat(result.companyName()).isEqualTo(company);
  }

  // 9a
  @Test
  void 이름이_비고_회원종류도_틀리면_이름_메시지가_먼저다() {
    // Given 이름 빈 값 + FOO
    // When / Then
    assertInvalid(() -> route("", "FOO", "가나다", null), NAME_MSG);
  }

  // 9b
  @Test
  void 회원종류가_틀리고_조합도_틀리면_회원종류_메시지가_먼저다() {
    // Given FOO + 회사명·코드 둘 다 없음
    // When / Then
    assertInvalid(() -> route(NAME, "FOO", null, null), TYPE_MSG);
  }
}
