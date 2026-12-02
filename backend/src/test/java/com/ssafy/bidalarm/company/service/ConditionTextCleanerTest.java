package com.ssafy.bidalarm.company.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.bidalarm.company.dto.CleanKeywords;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

class ConditionTextCleanerTest {

  private static final String INC_LEN = "관심 키워드는 한 개에 50자까지 넣을 수 있어요";
  private static final String INC_CNT = "관심 키워드는 20개까지 넣을 수 있어요";
  private static final String EXC_LEN = "제외 키워드는 한 개에 50자까지 넣을 수 있어요";
  private static final String EXC_CNT = "제외 키워드는 20개까지 넣을 수 있어요";
  private static final String CAT_LEN = "관심 분류는 한 개에 100자까지 넣을 수 있어요";
  private static final String CAT_CNT = "관심 분류는 20개까지 넣을 수 있어요";
  private static final String OVERLAP = "같은 키워드를 관심과 제외에 둘 다 넣을 수 없어요";

  private static final List<String> NONE = List.of();

  private static void assertInvalid(ThrowingCallable call, String message) {
    assertThatThrownBy(call)
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> {
              assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT);
              assertThat(e.getMessage()).isEqualTo(message);
            });
  }

  private static List<String> distinct(int n) {
    List<String> list = new ArrayList<>();
    for (int i = 1; i <= n; i++) {
      list.add("k" + i);
    }
    return list;
  }

  // 1
  @Test
  void 앞뒤_공백_빈값_대소문자_중복을_정리하고_처음_것을_남긴다() {
    CleanKeywords r =
        ConditionTextCleaner.cleanKeywords(List.of("  AI ", "ai", "", "　클라우드\t", "AI"), NONE);

    assertThat(r.include()).containsExactly("AI", "클라우드");
  }

  // 2
  @Test
  void 안쪽_연속_공백은_한_칸으로_합쳐_중복으로_본다() {
    CleanKeywords r = ConditionTextCleaner.cleanKeywords(List.of("AI  보안", "AI　보안", "ai 보안"), NONE);

    assertThat(r.include()).containsExactly("AI 보안");
  }

  // 3
  @Test
  void null_원소와_공백뿐인_원소는_버린다() {
    CleanKeywords r = ConditionTextCleaner.cleanKeywords(Arrays.asList("AI", null, " "), NONE);

    assertThat(r.include()).containsExactly("AI");
  }

  // 4-a
  @Test
  void 앞뒤_공백을_지운_뒤_50자는_통과한다() {
    String k = "가".repeat(50); // 50자
    CleanKeywords r = ConditionTextCleaner.cleanKeywords(List.of(" " + k + " "), NONE);

    assertThat(r.include()).containsExactly(k);
  }

  // 4-b
  @Test
  void 관심_키워드가_51자면_길이_오류다() {
    String k = "가".repeat(51); // 51자

    assertInvalid(() -> ConditionTextCleaner.cleanKeywords(List.of(k), NONE), INC_LEN);
  }

  // 4-c
  @Test
  void 이모지는_코드포인트_50개까지_통과한다() {
    String k = "😀".repeat(50); // 50 코드포인트
    CleanKeywords r = ConditionTextCleaner.cleanKeywords(List.of(k), NONE);

    assertThat(r.include()).containsExactly(k);
  }

  // 4-d
  @Test
  void 이모지_51개면_길이_오류다() {
    String k = "😀".repeat(51); // 51 코드포인트

    assertInvalid(() -> ConditionTextCleaner.cleanKeywords(List.of(k), NONE), INC_LEN);
  }

  // 4-e
  @Test
  void 제외_키워드가_51자면_제외_길이_오류다() {
    String k = "가".repeat(51); // 51자

    assertInvalid(() -> ConditionTextCleaner.cleanKeywords(NONE, List.of(k)), EXC_LEN);
  }

  // 5-a
  @Test
  void 중복을_합친_뒤_20개면_통과하고_순서를_지킨다() {
    List<String> in = distinct(20);
    for (int i = 1; i <= 5; i++) {
      in.add("K" + i);
    }

    CleanKeywords r = ConditionTextCleaner.cleanKeywords(in, NONE);

    assertThat(r.include()).containsExactlyElementsOf(distinct(20));
  }

  // 5-b
  @Test
  void 서로_다른_관심_키워드_21개면_개수_오류다() {
    assertInvalid(() -> ConditionTextCleaner.cleanKeywords(distinct(21), NONE), INC_CNT);
  }

  // 5-c
  @Test
  void 서로_다른_제외_키워드_21개면_제외_개수_오류다() {
    assertInvalid(() -> ConditionTextCleaner.cleanKeywords(NONE, distinct(21)), EXC_CNT);
  }

  // 6
  @Test
  void 관심_21개_중_하나가_너무_길면_길이_오류가_먼저다() {
    List<String> in = distinct(20);
    in.add("가".repeat(51)); // 51자

    assertInvalid(() -> ConditionTextCleaner.cleanKeywords(in, NONE), INC_LEN);
  }

  // 7-a
  @Test
  void 앞뒤_공백만_다른_키워드가_양쪽에_있으면_겹침_오류다() {
    assertInvalid(() -> ConditionTextCleaner.cleanKeywords(List.of("보안"), List.of("보안 ")), OVERLAP);
  }

  // 7-b
  @Test
  void 대소문자만_다른_키워드가_양쪽에_있으면_겹침_오류다() {
    assertInvalid(
        () -> ConditionTextCleaner.cleanKeywords(List.of("Cloud"), List.of("cloud")), OVERLAP);
  }

  // 7-c
  @Test
  void 안쪽_공백만_다른_키워드가_양쪽에_있으면_겹침_오류다() {
    assertInvalid(
        () -> ConditionTextCleaner.cleanKeywords(List.of("AI 보안"), List.of("AI  보안")), OVERLAP);
  }

  // 8-a
  @Test
  void 관심_길이_오류와_겹침이_함께면_길이_오류가_먼저다() {
    String tooLong = "가".repeat(51); // 51자

    assertInvalid(
        () -> ConditionTextCleaner.cleanKeywords(List.of(tooLong, "보안"), List.of("보안")), INC_LEN);
  }

  // 8-b
  @Test
  void 제외_개수_오류와_겹침이_함께면_개수_오류가_먼저다() {
    List<String> exclude = distinct(20);
    exclude.add("보안"); // 서로 다른 21개, 관심과 겹침

    assertInvalid(() -> ConditionTextCleaner.cleanKeywords(List.of("보안"), exclude), EXC_CNT);
  }

  // 9-a
  @Test
  void 관심이_제외의_일부_문자열이어도_겹침이_아니다() {
    CleanKeywords r = ConditionTextCleaner.cleanKeywords(List.of("AI"), List.of("AI 보안"));

    assertThat(r.include()).containsExactly("AI");
    assertThat(r.exclude()).containsExactly("AI 보안");
  }

  // 9-b
  @Test
  void 전각_영문은_반각과_다른_키워드로_본다() {
    CleanKeywords r = ConditionTextCleaner.cleanKeywords(List.of("ＡＩ", "AI"), NONE); // ＡＩ, AI

    assertThat(r.include()).containsExactly("ＡＩ", "AI");
  }

  // 10-a
  @Test
  void 분류도_공백_빈값_중복을_정리한다() {
    List<String> r =
        ConditionTextCleaner.cleanCategories(List.of(" 정보통신 ", "정보통신", "정보  통신", "", "없는분류"));

    assertThat(r).containsExactly("정보통신", "정보 통신", "없는분류");
  }

  // 10-b
  @Test
  void 분류_100자는_통과한다() {
    String c = "가".repeat(100); // 100자

    assertThat(ConditionTextCleaner.cleanCategories(List.of(c))).containsExactly(c);
  }

  // 10-c
  @Test
  void 분류_101자면_길이_오류다() {
    String c = "가".repeat(101); // 101자

    assertInvalid(() -> ConditionTextCleaner.cleanCategories(List.of(c)), CAT_LEN);
  }

  // 10-d
  @Test
  void 서로_다른_분류_21개면_개수_오류다() {
    assertInvalid(() -> ConditionTextCleaner.cleanCategories(distinct(21)), CAT_CNT);
  }
}
