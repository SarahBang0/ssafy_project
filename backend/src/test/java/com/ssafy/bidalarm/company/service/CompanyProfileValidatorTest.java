package com.ssafy.bidalarm.company.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.company.dto.CompanyProfileInput;
import com.ssafy.bidalarm.company.dto.CompanyProfileRequest;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.service.MemberInputValidator;
import jakarta.validation.Validation;
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** FR-USER-03.3 회사 프로필 입력 정리·검사. Spring·DB 없는 순수 단위 테스트. */
class CompanyProfileValidatorTest {

  private static final String NAME_MSG = "회사명은 1~100자로 입력해 주세요";
  private static final String BUSINESS_NO_MSG = "사업자번호는 숫자 10자리로 입력해 주세요";
  private static final String REGION_MSG = "소재 지역은 목록에서 골라 주세요";
  private static final String INDUSTRY_MSG = "업종은 100자까지 입력할 수 있어요";

  // 전각 공백 U+3000, 전각 하이픈 U+FF0D, 이모지(😀) U+1F600
  private static final String FULL_SPACE = "　";
  private static final String FULL_HYPHEN = "－";
  private static final String EMOJI = "😀";

  private final CompanyProfileValidator validator =
      new CompanyProfileValidator(
          new MemberInputValidator(Validation.buildDefaultValidatorFactory().getValidator()),
          new RegionCatalog(new ObjectMapper()));

  private static void assertInvalid(ThrowingCallable call, String message) {
    assertThatThrownBy(call)
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> {
              assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT);
              assertThat(e.getMessage()).isEqualTo(message);
            });
  }

  /** 모든 칸이 맞는 값인 요청. 한 칸만 바꿀 때 바탕으로 쓴다. */
  private static CompanyProfileRequest valid(
      String name, String businessNo, String region, String industry) {
    return new CompanyProfileRequest(name, businessNo, region, industry, null);
  }

  private static CompanyProfileRequest withName(String name) {
    return valid(name, "1234567890", "경기도", "소프트웨어 개발");
  }

  private static CompanyProfileRequest withBusinessNo(String businessNo) {
    return valid("가나다건설", businessNo, "경기도", "소프트웨어 개발");
  }

  private static CompanyProfileRequest withRegion(String region) {
    return valid("가나다건설", "1234567890", region, "소프트웨어 개발");
  }

  private static CompanyProfileRequest withIndustry(String industry) {
    return valid("가나다건설", "1234567890", "경기도", industry);
  }

  // 1
  @Test
  void 네_칸의_앞뒤_공백과_사업자번호_하이픈을_정리해_돌려준다() {
    // Given 앞 전각 공백이 있는 회사명, 하이픈 번호, 공백 낀 지역·업종
    CompanyProfileRequest request =
        valid(FULL_SPACE + "가나다건설 ", "123-45-67890", " 경기도 ", " 소프트웨어 개발 ");

    // When
    CompanyProfileInput input = validator.validate(request);

    // Then
    assertThat(input.name()).isEqualTo("가나다건설");
    assertThat(input.businessNo()).isEqualTo("1234567890");
    assertThat(input.region()).isEqualTo("경기도");
    assertThat(input.industry()).isEqualTo("소프트웨어 개발");
  }

  // 2
  @Test
  void 회사명이_101자이면_회사명_문구로_400이다() {
    assertInvalid(() -> validator.validate(withName("가".repeat(101))), NAME_MSG);
  }

  // 3
  @Test
  void 사업자번호_앞뒤_공백은_제거한다() {
    CompanyProfileInput input = validator.validate(withBusinessNo(" 1234567890 "));

    assertThat(input.businessNo()).isEqualTo("1234567890");
  }

  // 4
  @ParameterizedTest
  @ValueSource(
      strings = {
        "123456789", // 9자리
        "12345678901", // 11자리
        "１２３４５６７８９０", // 전각 숫자 10자리
        "123 45 67890", // 안쪽 공백
        "123－45－67890" // 전각 하이픈
      })
  void 사업자번호가_숫자_10자리가_아니면_사업자번호_문구로_400이다(String businessNo) {
    assertInvalid(() -> validator.validate(withBusinessNo(businessNo)), BUSINESS_NO_MSG);
  }

  // 5
  @Test
  void 사업자번호가_하이픈뿐이면_null이다() {
    CompanyProfileInput input = validator.validate(withBusinessNo("---"));

    assertThat(input.businessNo()).isNull();
  }

  // 6
  @Test
  void 시도_시군구_지역은_그대로_통과한다() {
    CompanyProfileInput input = validator.validate(withRegion("경기도 수원시"));

    assertThat(input.region()).isEqualTo("경기도 수원시");
  }

  // 7
  @Test
  void 목록에_없는_지역은_지역_문구로_400이다() {
    assertInvalid(() -> validator.validate(withRegion("광주광역시")), REGION_MSG);
  }

  // 8
  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"", " 　 "}) // 빈 값, 일반 공백+전각 공백뿐
  void 사업자번호_지역_업종이_비어_있으면_세_칸_모두_null이다(String blank) {
    CompanyProfileInput input = validator.validate(valid("가나다건설", blank, blank, blank));

    assertThat(input.businessNo()).isNull();
    assertThat(input.region()).isNull();
    assertThat(input.industry()).isNull();
  }

  // 9
  @Test
  void 업종_이모지_100개는_그대로_통과한다() {
    String industry = EMOJI.repeat(100); // 코드포인트 100개, length 200

    CompanyProfileInput input = validator.validate(withIndustry(industry));

    assertThat(input.industry()).isEqualTo(industry);
  }

  // 9
  @Test
  void 업종이_101자이면_업종_문구로_400이다() {
    assertInvalid(() -> validator.validate(withIndustry("가".repeat(101))), INDUSTRY_MSG);
  }

  static Stream<Arguments> 여러_칸이_틀린_요청() {
    return Stream.of(
        Arguments.of(valid("가".repeat(101), "123456789", "경기도", "소프트웨어 개발"), NAME_MSG),
        Arguments.of(valid("가나다건설", "123456789", "광주광역시", "소프트웨어 개발"), BUSINESS_NO_MSG),
        Arguments.of(valid("가나다건설", "1234567890", "광주광역시", "가".repeat(101)), REGION_MSG));
  }

  // 10
  @ParameterizedTest
  @MethodSource("여러_칸이_틀린_요청")
  void 여러_칸이_틀리면_순서상_첫_하나의_문구만_400이다(CompanyProfileRequest request, String message) {
    assertInvalid(() -> validator.validate(request), message);
  }
}
