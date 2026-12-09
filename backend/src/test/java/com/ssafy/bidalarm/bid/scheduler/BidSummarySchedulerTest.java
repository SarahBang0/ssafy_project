package com.ssafy.bidalarm.bid.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.ssafy.bidalarm.bid.service.BidSummaryRound;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.task.TaskSchedulingAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.Scheduled;

/** FR-AI-02.4 케이스 8~9. 3줄 요약 만들기 정기 실행. */
@ExtendWith(OutputCaptureExtension.class)
class BidSummarySchedulerTest {

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withBean(BidSummaryRound.class, () -> mock(BidSummaryRound.class))
          .withUserConfiguration(BidSummaryScheduler.class);

  // 8
  @Test
  void ai_summary_enabled가_true면_스케줄러_빈이_있다() {
    runner
        .withPropertyValues("ai.summary.enabled=true")
        .run(ctx -> assertThat(ctx).hasSingleBean(BidSummaryScheduler.class));
  }

  // 8
  @Test
  void ai_summary_enabled가_false면_스케줄러_빈이_없다() {
    runner
        .withPropertyValues("ai.summary.enabled=false")
        .run(ctx -> assertThat(ctx).doesNotHaveBean(BidSummaryScheduler.class));
  }

  // 9
  @Test
  void 회차가_예외를_던져도_run은_던지지_않고_WARN_한_줄을_남기고_다음_run에서_다시_부른다(CapturedOutput output) {
    // Given
    BidSummaryRound round = mock(BidSummaryRound.class);
    doThrow(new RuntimeException("요약 회차 실패")).when(round).runOnce();
    BidSummaryScheduler scheduler = new BidSummaryScheduler(round);

    // When
    assertThatCode(scheduler::run).doesNotThrowAnyException();

    // Then
    long warnLines =
        Arrays.stream(output.getAll().split("\\R"))
            .filter(line -> line.contains("WARN") && line.contains("요약 회차 실패"))
            .count();
    assertThat(warnLines).isEqualTo(1);
    assertThatCode(scheduler::run).doesNotThrowAnyException();
    verify(round, times(2)).runOnce();
  }

  // 9
  @Test
  void run은_처음_1분_뒤에_시작하고_5분_간격_설정값을_읽는다() throws Exception {
    // Given / When
    Scheduled scheduled = BidSummaryScheduler.class.getMethod("run").getAnnotation(Scheduled.class);

    // Then
    assertThat(scheduled).isNotNull();
    assertThat(scheduled.initialDelay()).isEqualTo(60000L);
    assertThat(scheduled.fixedDelayString()).isEqualTo("${ai.summary.delay-ms:300000}");
  }

  private final ApplicationContextRunner schedulingRunner =
      new ApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(TaskSchedulingAutoConfiguration.class))
          .withBean(BidSummaryRound.class, () -> mock(BidSummaryRound.class))
          .withPropertyValues("collect.schedule.enabled=true")
          .withUserConfiguration(
              BidScheduleConfig.class, BidSummarySchedulingConfig.class, BidSummaryScheduler.class);

  // 참고 1
  @Test
  void run은_요약_전용_예약_스레드를_쓰도록_지정되어_있다() throws Exception {
    // Given / When
    Scheduled scheduled = BidSummaryScheduler.class.getMethod("run").getAnnotation(Scheduled.class);

    // Then
    assertThat(scheduled.scheduler()).isEqualTo("bidSummaryTaskScheduler");
  }

  // 참고 1
  @Test
  void 요약_전용_예약_스레드와_기본_예약_스레드가_서로_다른_빈으로_함께_있다() {
    schedulingRunner
        .withPropertyValues("ai.summary.enabled=true")
        .run(
            ctx -> {
              assertThat(ctx).hasBean("bidSummaryTaskScheduler");
              assertThat(ctx).hasBean("taskScheduler");
              assertThat(ctx.getBean("bidSummaryTaskScheduler", TaskScheduler.class))
                  .isNotSameAs(ctx.getBean("taskScheduler", TaskScheduler.class));
            });
  }

  // 참고 1
  @Test
  void 요약이_꺼져_있어도_기본_예약_스레드는_있다() {
    schedulingRunner
        .withPropertyValues("ai.summary.enabled=false")
        .run(ctx -> assertThat(ctx).hasBean("taskScheduler"));
  }
}
