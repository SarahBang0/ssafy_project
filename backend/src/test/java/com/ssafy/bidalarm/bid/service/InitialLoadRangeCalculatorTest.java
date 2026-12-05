package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

class InitialLoadRangeCalculatorTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  private static InitialLoadRangeCalculator calculatorAt(LocalDateTime nowKst) {
    return new InitialLoadRangeCalculator(Clock.fixed(nowKst.atZone(KST).toInstant(), KST));
  }

  private static LocalDateTime t(int y, int mo, int d, int h, int mi, int s) {
    return LocalDateTime.of(y, mo, d, h, mi, s);
  }

  private static void assertNovemberThirtyRanges(List<CollectRange> ranges) {
    assertThat(ranges).hasSize(3);
    assertThat(ranges.get(0).start()).isEqualTo(t(2026, 8, 30, 14, 0, 0));
    assertThat(ranges.get(0).end()).isEqualTo(t(2026, 9, 30, 14, 0, 0));
    assertThat(ranges.get(1).start()).isEqualTo(t(2026, 9, 30, 14, 0, 0));
    assertThat(ranges.get(1).end()).isEqualTo(t(2026, 10, 30, 14, 0, 0));
    assertThat(ranges.get(2).start()).isEqualTo(t(2026, 10, 30, 14, 0, 0));
    assertThat(ranges.get(2).end()).isEqualTo(t(2026, 11, 30, 14, 0, 0));
  }

  @Test
  void 현재_14시00분30초면_오래된_순_3구간을_분_단위로_계산한다() {
    InitialLoadRangeCalculator calculator = calculatorAt(t(2026, 11, 30, 14, 0, 30));

    List<CollectRange> ranges = calculator.calculate();

    assertNovemberThirtyRanges(ranges);
  }

  @Test
  void 현재가_정각_14시00분00초여도_같은_3구간이다() {
    InitialLoadRangeCalculator calculator = calculatorAt(t(2026, 11, 30, 14, 0, 0));

    List<CollectRange> ranges = calculator.calculate();

    assertNovemberThirtyRanges(ranges);
  }

  @Test
  void 시계가_UTC_표기여도_KST로_계산한다() {
    Clock utcClock = Clock.fixed(Instant.parse("2026-11-30T05:00:30Z"), ZoneOffset.UTC);
    InitialLoadRangeCalculator calculator = new InitialLoadRangeCalculator(utcClock);

    List<CollectRange> ranges = calculator.calculate();

    assertNovemberThirtyRanges(ranges);
  }

  @Test
  void 현재_5월31일이면_31일_30일_31일_구간으로_나뉜다() {
    InitialLoadRangeCalculator calculator = calculatorAt(t(2026, 5, 31, 10, 0, 0));

    List<CollectRange> ranges = calculator.calculate();

    assertThat(ranges).hasSize(3);
    assertThat(ranges.get(0).start()).isEqualTo(t(2026, 2, 28, 10, 0, 0));
    assertThat(ranges.get(0).end()).isEqualTo(t(2026, 3, 31, 10, 0, 0));
    assertThat(ranges.get(1).start()).isEqualTo(t(2026, 3, 31, 10, 0, 0));
    assertThat(ranges.get(1).end()).isEqualTo(t(2026, 4, 30, 10, 0, 0));
    assertThat(ranges.get(2).start()).isEqualTo(t(2026, 4, 30, 10, 0, 0));
    assertThat(ranges.get(2).end()).isEqualTo(t(2026, 5, 31, 10, 0, 0));
  }

  @Test
  void 현재_3월31일이면_연도를_넘어_31일_28일_31일_구간으로_나뉜다() {
    InitialLoadRangeCalculator calculator = calculatorAt(t(2026, 3, 31, 10, 0, 0));

    List<CollectRange> ranges = calculator.calculate();

    assertThat(ranges).hasSize(3);
    assertThat(ranges.get(0).start()).isEqualTo(t(2025, 12, 31, 10, 0, 0));
    assertThat(ranges.get(0).end()).isEqualTo(t(2026, 1, 31, 10, 0, 0));
    assertThat(ranges.get(1).start()).isEqualTo(t(2026, 1, 31, 10, 0, 0));
    assertThat(ranges.get(1).end()).isEqualTo(t(2026, 2, 28, 10, 0, 0));
    assertThat(ranges.get(2).start()).isEqualTo(t(2026, 2, 28, 10, 0, 0));
    assertThat(ranges.get(2).end()).isEqualTo(t(2026, 3, 31, 10, 0, 0));
  }

  @Test
  void 구간은_빈틈과_겹침이_없고_전체가_끝에서_3개월_전부터_초를_버린_지금까지다() {
    List<LocalDateTime> nows =
        List.of(t(2026, 11, 30, 14, 0, 30), t(2026, 5, 31, 10, 0, 0), t(2026, 3, 31, 10, 0, 0));

    for (LocalDateTime now : nows) {
      List<CollectRange> ranges = calculatorAt(now).calculate();

      LocalDateTime expectedEnd = now.withSecond(0).withNano(0);
      assertThat(ranges).hasSize(3);
      assertThat(ranges.get(0).end()).isEqualTo(ranges.get(1).start());
      assertThat(ranges.get(1).end()).isEqualTo(ranges.get(2).start());
      assertThat(ranges.get(2).end()).isEqualTo(expectedEnd);
      assertThat(ranges.get(0).start()).isEqualTo(expectedEnd.minusMonths(3));
    }
  }

  @Test
  void 일년_매일과_윤일에도_모든_구간_길이는_0초과_31일이하다() {
    for (LocalDate day = LocalDate.of(2026, 1, 1);
        !day.isAfter(LocalDate.of(2026, 12, 31));
        day = day.plusDays(1)) {
      assertRangeLengthsWithinLimit(day.atTime(10, 0));
    }
    assertRangeLengthsWithinLimit(t(2028, 2, 29, 10, 0, 0));
  }

  private static void assertRangeLengthsWithinLimit(LocalDateTime now) {
    List<CollectRange> ranges = calculatorAt(now).calculate();

    assertThat(ranges).as("구간 수 %s", now).hasSize(3);
    for (CollectRange range : ranges) {
      Duration length = Duration.between(range.start(), range.end());
      assertThat(length).as("%s의 구간 %s", now, range).isGreaterThan(Duration.ZERO);
      assertThat(length).as("%s의 구간 %s", now, range).isLessThanOrEqualTo(Duration.ofDays(31));
    }
  }

  @Test
  void 첫_구간의_API_파라미터는_YYYYMMDDHHMM_형식이다() {
    InitialLoadRangeCalculator calculator = calculatorAt(t(2026, 11, 30, 14, 0, 30));

    List<CollectRange> ranges = calculator.calculate();

    assertThat(ranges).isNotEmpty();
    assertThat(ranges.get(0).startParam()).isEqualTo("202608301400");
    assertThat(ranges.get(0).endParam()).isEqualTo("202609301400");
  }
}
