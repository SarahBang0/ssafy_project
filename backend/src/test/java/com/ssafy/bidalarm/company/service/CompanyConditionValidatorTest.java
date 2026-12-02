package com.ssafy.bidalarm.company.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.bidalarm.company.dto.CompanyConditions;
import com.ssafy.bidalarm.company.dto.CompanyConditionsRequest;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.util.List;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

class CompanyConditionValidatorTest {

  private static final String NEGATIVE = "예산은 0원 이상으로 넣어 주세요";
  private static final String REVERSED = "예산 하한이 상한보다 클 수 없어요";
  private static final String INC_LEN = "관심 키워드는 한 개에 50자까지 넣을 수 있어요";
  private static final String OVERLAP = "같은 키워드를 관심과 제외에 둘 다 넣을 수 없어요";

  private static void assertInvalid(ThrowingCallable call, String message) {
    assertThatThrownBy(call)
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> {
              assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT);
              assertThat(e.getMessage()).isEqualTo(message);
            });
  }

  private static CompanyConditionsRequest budget(Long min, Long max) {
    return new CompanyConditionsRequest(null, null, min, max, null, null);
  }

  // 1
  @Test
  void 예산_하한이_음수이면_음수_문구로_400이다() {
    assertInvalid(() -> CompanyConditionValidator.validate(budget(-1L, null)), NEGATIVE);
  }

  // 1
  @Test
  void 예산_상한이_음수이면_음수_문구로_400이다() {
    assertInvalid(() -> CompanyConditionValidator.validate(budget(null, -1L)), NEGATIVE);
  }

  // 2
  @Test
  void 예산_하한이_상한보다_크면_역전_문구로_400이다() {
    assertInvalid(() -> CompanyConditionValidator.validate(budget(1000L, 999L)), REVERSED);
  }

  // 3
  @Test
  void 예산_하한과_상한이_같으면_통과한다() {
    CompanyConditions c = CompanyConditionValidator.validate(budget(1000L, 1000L));
    assertThat(c.budgetMin()).isEqualTo(1000L);
    assertThat(c.budgetMax()).isEqualTo(1000L);
  }

  // 3
  @Test
  void 예산_하한_0과_상한_없음이면_통과한다() {
    CompanyConditions c = CompanyConditionValidator.validate(budget(0L, null));
    assertThat(c.budgetMin()).isEqualTo(0L);
    assertThat(c.budgetMax()).isNull();
  }

  // 3
  @Test
  void 예산_하한_없음과_상한만_있으면_통과한다() {
    CompanyConditions c = CompanyConditionValidator.validate(budget(null, 5000L));
    assertThat(c.budgetMin()).isNull();
    assertThat(c.budgetMax()).isEqualTo(5000L);
  }

  // 3
  @Test
  void 예산_둘_다_없으면_통과한다() {
    CompanyConditions c = CompanyConditionValidator.validate(budget(null, null));
    assertThat(c.budgetMin()).isNull();
    assertThat(c.budgetMax()).isNull();
  }

  // 3
  @Test
  void 예산_상한이_Long_최댓값이어도_통과한다() {
    CompanyConditions c = CompanyConditionValidator.validate(budget(null, Long.MAX_VALUE));
    assertThat(c.budgetMax()).isEqualTo(Long.MAX_VALUE);
  }

  // 4
  @Test
  void 예산_둘_다_음수이면_음수_문구가_먼저다() {
    assertInvalid(() -> CompanyConditionValidator.validate(budget(-1L, -2L)), NEGATIVE);
  }

  // 5
  @Test
  void 빈_칸은_빈_목록_null_예산_false로_채운다() {
    CompanyConditions c =
        CompanyConditionValidator.validate(
            new CompanyConditionsRequest(null, null, null, null, null, null));
    assertThat(c.includeKeywords()).isEmpty();
    assertThat(c.excludeKeywords()).isEmpty();
    assertThat(c.budgetMin()).isNull();
    assertThat(c.budgetMax()).isNull();
    assertThat(c.categories()).isEmpty();
    assertThat(c.negotiationOnly()).isFalse();
  }

  // 6
  @Test
  void 정상_입력은_다듬어서_그대로_돌려준다() {
    CompanyConditions c =
        CompanyConditionValidator.validate(
            new CompanyConditionsRequest(
                List.of(" AI "), List.of("유지보수"), 0L, 5000L, List.of(" 정보통신 "), true));
    assertThat(c.includeKeywords()).containsExactly("AI");
    assertThat(c.excludeKeywords()).containsExactly("유지보수");
    assertThat(c.budgetMin()).isEqualTo(0L);
    assertThat(c.budgetMax()).isEqualTo(5000L);
    assertThat(c.categories()).containsExactly("정보통신");
    assertThat(c.negotiationOnly()).isTrue();
  }

  // 7
  @Test
  void 관심_키워드_길이_오류와_예산_음수가_같이_있으면_관심_길이_문구가_먼저다() {
    CompanyConditionsRequest r =
        new CompanyConditionsRequest(List.of("가".repeat(51)), null, -1L, null, null, null);
    assertInvalid(() -> CompanyConditionValidator.validate(r), INC_LEN);
  }

  // 8
  @Test
  void 키워드_겹침과_예산_역전이_같이_있으면_겹침_문구가_먼저다() {
    CompanyConditionsRequest r =
        new CompanyConditionsRequest(List.of("보안"), List.of("보안"), 1000L, 999L, null, null);
    assertInvalid(() -> CompanyConditionValidator.validate(r), OVERLAP);
  }

  // 9
  @Test
  void 예산_역전과_분류_길이_오류가_같이_있으면_역전_문구가_먼저다() {
    CompanyConditionsRequest r =
        new CompanyConditionsRequest(null, null, 1000L, 999L, List.of("가".repeat(101)), null);
    assertInvalid(() -> CompanyConditionValidator.validate(r), REVERSED);
  }
}
