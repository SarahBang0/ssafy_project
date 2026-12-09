package com.ssafy.bidalarm.bid.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.ssafy.bidalarm.bid.service.BidChangeNoteRound;
import com.ssafy.bidalarm.bid.service.BidSummaryRound;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.task.TaskSchedulingAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/** FR-AI-06.4 케이스 10. 해설 전용 예약 스레드 (AI-02.4 참고 1과 같은 틀). 설정 클래스는 이름으로 불러 Green 전엔 「없음」으로 실패한다. */
class BidChangeNoteSchedulingConfigTest {

  private static Class<?> configClass() throws ClassNotFoundException {
    return Class.forName("com.ssafy.bidalarm.bid.scheduler.BidChangeNoteSchedulingConfig");
  }

  private ApplicationContextRunner runner() throws ClassNotFoundException {
    return new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(TaskSchedulingAutoConfiguration.class))
        .withBean(BidSummaryRound.class, () -> mock(BidSummaryRound.class))
        .withBean(BidChangeNoteRound.class, () -> mock(BidChangeNoteRound.class))
        .withPropertyValues("collect.schedule.enabled=true")
        .withUserConfiguration(
            BidScheduleConfig.class,
            BidSummarySchedulingConfig.class,
            BidSummaryScheduler.class,
            configClass(),
            BidChangeNoteScheduler.class);
  }

  // 10
  @Test
  void run은_해설_전용_예약_스레드를_쓰도록_지정되어_있다() throws Exception {
    // Given / When
    Scheduled scheduled =
        BidChangeNoteScheduler.class.getMethod("run").getAnnotation(Scheduled.class);

    // Then
    assertThat(scheduled).isNotNull();
    assertThat(scheduled.scheduler()).isEqualTo("bidChangeNoteTaskScheduler");
  }

  // 10
  @Test
  void 해설이_켜지면_전용_예약_스레드_빈이_풀_1개와_이름_앞부분으로_있다() throws Exception {
    runner()
        .withPropertyValues("ai.changenote.enabled=true")
        .run(
            ctx -> {
              assertThat(ctx).hasBean("bidChangeNoteTaskScheduler");
              ThreadPoolTaskScheduler s =
                  ctx.getBean("bidChangeNoteTaskScheduler", ThreadPoolTaskScheduler.class);
              assertThat(s.getScheduledThreadPoolExecutor().getCorePoolSize()).isEqualTo(1);
              assertThat(s.getThreadNamePrefix()).isEqualTo("bid-change-note-");
            });
  }

  // 10
  @ParameterizedTest(name = "요약 켬={0}")
  @ValueSource(booleans = {false, true})
  void 해설을_켜면_요약이_꺼져_있든_켜져_있든_앱_문맥이_뜨고_기본_예약_스레드가_있다(boolean summaryOn) throws Exception {
    runner()
        .withPropertyValues("ai.changenote.enabled=true", "ai.summary.enabled=" + summaryOn)
        .run(
            ctx -> {
              assertThat(ctx).hasNotFailed();
              assertThat(ctx).hasBean("taskScheduler");
            });
  }
}
