package com.ssafy.bidalarm.prespec.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** FR-DATA-10.2 후보 본공고 고르기 (순수 로직). */
class PreSpecNoticePickerTest {

  private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 1, 9, 0);
  private static final LocalDateTime T2 = LocalDateTime.of(2026, 12, 2, 9, 0);

  final PreSpecNoticePicker picker = new PreSpecNoticePicker();

  @Test
  @DisplayName("1. 후보가 하나이고 000 행이 있으면 그 번호를 고른다")
  void 후보가_하나면_그_번호를_고른다() {
    assertThat(picker.pick("A", Map.of("A", T1))).contains("A");
  }

  @Test
  @DisplayName("2. 공백·빈 조각은 건너뛰고 공고일시가 가장 이른 번호를 고른다")
  void 공백과_빈_조각을_건너뛰고_가장_이른_공고를_고른다() {
    assertThat(picker.pick(" A , B,,C ", Map.of("A", T2, "B", T1))).contains("B");
  }

  @Test
  @DisplayName("2. bid에 없는 후보는 제외한다")
  void bid에_없는_후보는_제외한다() {
    assertThat(picker.pick("C,A", Map.of("A", T2))).contains("A");
  }

  @Test
  @DisplayName("3. 공고일시가 같으면 번호 사전순으로 앞선 번호를 고른다")
  void 공고일시가_같으면_번호_앞선_것을_고른다() {
    assertThat(picker.pick("B,A", Map.of("A", T1, "B", T1))).contains("A");
  }

  @Test
  @DisplayName("3. 000 행이 없는 번호(맵에 없음)는 제외하고 다음 후보를 고른다")
  void 일시가_없는_번호는_제외하고_다음_후보를_고른다() {
    assertThat(picker.pick("A,B", Map.of("B", T2))).contains("B");
  }

  @Test
  @DisplayName("4. null이면 고르지 않는다")
  void null이면_고르지_않는다() {
    assertThat(picker.pick(null, Map.of("A", T1))).isEmpty();
  }

  @Test
  @DisplayName("4. 빈 문자열이면 고르지 않는다")
  void 빈_문자열이면_고르지_않는다() {
    assertThat(picker.pick("", Map.of("A", T1))).isEmpty();
  }

  @Test
  @DisplayName("4. 후보가 모두 bid에 없으면 고르지 않는다")
  void 후보가_모두_bid에_없으면_고르지_않는다() {
    assertThat(picker.pick("A,B", Map.of("Z", T1))).isEmpty();
  }
}
