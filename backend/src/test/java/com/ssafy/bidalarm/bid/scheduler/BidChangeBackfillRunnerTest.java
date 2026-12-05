package com.ssafy.bidalarm.bid.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.ssafy.bidalarm.bid.service.BidChangeBackfill;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.core.annotation.Order;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** FR-DATA-06.5 변경 내역 일괄 계산 러너 (설정 collect.bid-change.backfill.enabled). */
class BidChangeBackfillRunnerTest {

  private static final String FLAG = "collect.bid-change.backfill.enabled";

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withBean(BidChangeBackfill.class, () -> mock(BidChangeBackfill.class))
          .withUserConfiguration(BidChangeBackfillRunner.class);

  // 케이스 4
  @Test
  void 설정이_없으면_러너_빈이_없다() {
    contextRunner.run(ctx -> assertThat(ctx).doesNotHaveBean(BidChangeBackfillRunner.class));
  }

  // 케이스 4
  @Test
  void 설정이_false이면_러너_빈이_없다() {
    contextRunner
        .withPropertyValues(FLAG + "=false")
        .run(ctx -> assertThat(ctx).doesNotHaveBean(BidChangeBackfillRunner.class));
  }

  // 케이스 4
  @Test
  void 러너의_실행_순서_번호는_8이다() {
    // Given / When
    Order order = AnnotationUtils.findAnnotation(BidChangeBackfillRunner.class, Order.class);

    // Then
    assertThat(order).isNotNull();
    assertThat(order.value()).isEqualTo(8);
  }

  // 케이스 4
  @Nested
  @SpringBootTest(properties = FLAG + "=true")
  class 설정을_켠_앱_시작 {

    @MockitoBean BidChangeBackfill backfill;

    @Test
    void 앱이_시작되면_일괄_계산을_정확히_한_번_부른다() {
      // Given: 가짜 backfill, 설정 true
      // When: 앱 시작은 이미 끝남
      // Then
      verify(backfill, times(1)).run();
    }
  }

  // 케이스 5
  @Nested
  @SpringBootTest(
      properties = {
        FLAG + "=true",
        "collect.schedule.enabled=false",
        "collect.initial-load.enabled=false"
      })
  class 수집_설정을_끄고_이_설정만_켠_앱_시작 {

    @MockitoBean BidChangeBackfill backfill;

    @Autowired ApplicationContext context;

    @Test
    void 러너_빈이_있고_일괄_계산을_한_번_부른다() {
      // Given / When: 앱 시작은 이미 끝남
      // Then
      assertThat(context.getBeanNamesForType(BidChangeBackfillRunner.class)).hasSize(1);
      verify(backfill, times(1)).run();
    }
  }

  @TestConfiguration
  static class ThrowingBackfillConfig {
    static BidChangeBackfill backfill;

    @Bean
    @Primary
    BidChangeBackfill throwingBackfill() {
      backfill = mock(BidChangeBackfill.class);
      doThrow(new IllegalStateException("backfill-boom")).when(backfill).run();
      return backfill;
    }
  }

  // 케이스 6
  @Nested
  @ExtendWith(OutputCaptureExtension.class)
  @SpringBootTest(properties = FLAG + "=true")
  @Import(ThrowingBackfillConfig.class)
  class 일괄_계산이_예외를_던지는_앱_시작 {

    @Autowired ApplicationContext context;

    @Test
    void 계산이_실패해도_앱은_시작되고_ERROR_로그가_남는다(CapturedOutput output) {
      // Given: run()이 예외를 던지는 가짜
      // When: 앱 시작은 이미 끝남
      // Then
      assertThat(context).isNotNull();
      verify(ThrowingBackfillConfig.backfill, times(1)).run();
      assertThat(output.getAll()).contains("ERROR").contains("backfill-boom");
    }
  }
}
