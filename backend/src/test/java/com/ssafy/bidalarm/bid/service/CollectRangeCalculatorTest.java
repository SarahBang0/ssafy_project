package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.service.CollectRange.SkipReason;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CollectRangeCalculatorTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  private static CollectRangeCalculator calculatorAt(LocalDateTime nowKst) {
    return new CollectRangeCalculator(Clock.fixed(nowKst.atZone(KST).toInstant(), KST));
  }

  private static LocalDateTime t(int y, int mo, int d, int h, int mi, int s) {
    return LocalDateTime.of(y, mo, d, h, mi, s);
  }

  @Test
  void 마지막성공끝_12시_현재_14시00분30초면_11시30분부터_14시까지_수집한다() {
    CollectRangeCalculator calculator = calculatorAt(t(2026, 11, 26, 14, 0, 30));

    CollectRange range = calculator.calculate(Optional.of(t(2026, 11, 26, 12, 0, 0)));

    assertThat(range.shouldCollect()).isTrue();
    assertThat(range.start()).isEqualTo(t(2026, 11, 26, 11, 30, 0));
    assertThat(range.end()).isEqualTo(t(2026, 11, 26, 14, 0, 0));
  }

  @Test
  void 현재가_정각_14시00분00초면_끝은_14시다() {
    CollectRangeCalculator calculator = calculatorAt(t(2026, 11, 26, 14, 0, 0));

    CollectRange range = calculator.calculate(Optional.of(t(2026, 11, 26, 12, 0, 0)));

    assertThat(range.shouldCollect()).isTrue();
    assertThat(range.start()).isEqualTo(t(2026, 11, 26, 11, 30, 0));
    assertThat(range.end()).isEqualTo(t(2026, 11, 26, 14, 0, 0));
  }

  @Test
  void 마지막성공끝이_없으면_이력없음으로_수집하지_않는다() {
    CollectRangeCalculator calculator = calculatorAt(t(2026, 11, 26, 14, 0, 0));

    CollectRange range = calculator.calculate(Optional.empty());

    assertThat(range.shouldCollect()).isFalse();
    assertThat(range.skipReason()).isEqualTo(SkipReason.NO_HISTORY);
  }

  @Test
  void 시작과_끝이_같으면_빈구간으로_수집하지_않는다() {
    CollectRangeCalculator calculator = calculatorAt(t(2026, 11, 26, 11, 30, 45));

    CollectRange range = calculator.calculate(Optional.of(t(2026, 11, 26, 12, 0, 0)));

    assertThat(range.shouldCollect()).isFalse();
    assertThat(range.skipReason()).isEqualTo(SkipReason.EMPTY_RANGE);
  }

  @Test
  void 시작이_끝보다_늦으면_빈구간으로_수집하지_않는다() {
    CollectRangeCalculator calculator = calculatorAt(t(2026, 11, 26, 11, 10, 0));

    CollectRange range = calculator.calculate(Optional.of(t(2026, 11, 26, 12, 0, 0)));

    assertThat(range.shouldCollect()).isFalse();
    assertThat(range.skipReason()).isEqualTo(SkipReason.EMPTY_RANGE);
  }

  @Test
  void 구간이_정확히_31일이면_그대로_수집한다() {
    CollectRangeCalculator calculator = calculatorAt(t(2026, 11, 26, 11, 30, 0));

    CollectRange range = calculator.calculate(Optional.of(t(2026, 10, 26, 12, 0, 0)));

    assertThat(range.shouldCollect()).isTrue();
    assertThat(range.start()).isEqualTo(t(2026, 10, 26, 11, 30, 0));
    assertThat(range.end()).isEqualTo(t(2026, 11, 26, 11, 30, 0));
  }

  @Test
  void 구간이_31일_1분이면_끝을_시작_더하기_31일로_자른다() {
    CollectRangeCalculator calculator = calculatorAt(t(2026, 11, 26, 11, 31, 0));

    CollectRange range = calculator.calculate(Optional.of(t(2026, 10, 26, 12, 0, 0)));

    assertThat(range.shouldCollect()).isTrue();
    assertThat(range.start()).isEqualTo(t(2026, 10, 26, 11, 30, 0));
    assertThat(range.end()).isEqualTo(t(2026, 11, 26, 11, 30, 0));
  }

  @Test
  void 요청_파라미터는_YYYYMMDDHHMM_형식이고_0으로_채운다() {
    CollectRange normal = CollectRange.of(t(2026, 11, 26, 11, 30, 0), t(2026, 11, 26, 14, 0, 0));
    CollectRange padded = CollectRange.of(t(2026, 1, 5, 9, 5, 0), t(2026, 1, 5, 12, 0, 0));

    assertThat(normal.startParam()).isEqualTo("202611261130");
    assertThat(normal.endParam()).isEqualTo("202611261400");
    assertThat(padded.startParam()).isEqualTo("202601050905");
  }

  @Test
  void 시작이_전날_자정을_넘어도_날짜가_넘어가_계산된다() {
    CollectRangeCalculator calculator = calculatorAt(t(2026, 11, 27, 0, 20, 15));

    CollectRange range = calculator.calculate(Optional.of(t(2026, 11, 27, 0, 10, 0)));

    assertThat(range.shouldCollect()).isTrue();
    assertThat(range.start()).isEqualTo(t(2026, 11, 26, 23, 40, 0));
    assertThat(range.end()).isEqualTo(t(2026, 11, 27, 0, 20, 0));
  }

  @Test
  void Clock_시간대가_UTC여도_KST로_계산한다() {
    Clock utcClock = Clock.fixed(Instant.parse("2026-11-26T05:00:30Z"), ZoneId.of("UTC"));
    CollectRangeCalculator calculator = new CollectRangeCalculator(utcClock);

    CollectRange range = calculator.calculate(Optional.of(t(2026, 11, 26, 12, 0, 0)));

    assertThat(range.shouldCollect()).isTrue();
    assertThat(range.start()).isEqualTo(t(2026, 11, 26, 11, 30, 0));
    assertThat(range.end()).isEqualTo(t(2026, 11, 26, 14, 0, 0));
  }
}
