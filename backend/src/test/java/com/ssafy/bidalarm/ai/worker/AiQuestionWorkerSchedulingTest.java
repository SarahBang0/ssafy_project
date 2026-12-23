package com.ssafy.bidalarm.ai.worker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import com.ssafy.bidalarm.ai.client.AiClient;
import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import com.ssafy.bidalarm.ai.worker.AiQuestionWorkerConfig.AiQuestionExpiryJob;
import com.ssafy.bidalarm.ai.worker.AiQuestionWorkerConfig.AiQuestionWorkerJob;
import com.ssafy.bidalarm.bid.scheduler.BidCollectScheduler;
import com.ssafy.bidalarm.bid.scheduler.BidSummarySchedulingConfig;
import com.ssafy.bidalarm.bid.scheduler.LimitCollectScheduler;
import com.ssafy.bidalarm.bid.service.BidQualificationService;
import com.ssafy.bidalarm.company.service.CompanyProfileService;
import com.ssafy.bidalarm.prespec.mapper.PreSpecChecklistMapper;
import com.ssafy.bidalarm.prespec.scheduler.PreSpecCollectScheduler;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.task.TaskSchedulingAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.transaction.PlatformTransactionManager;

/** BUG-1818 AI 질문 작업자·만료 예약은 수집과 스레드를 나눠 쓴다. */
class AiQuestionWorkerSchedulingTest {

  private static final String AI_SCHEDULER = "aiQuestionTaskScheduler";
  private static final String AI_THREAD_PREFIX = "ai-question-";
  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-12-23T01:00:00Z"), ZoneId.of("Asia/Seoul"));

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(TaskSchedulingAutoConfiguration.class))
          .withBean(AiClient.class, () -> mock(AiClient.class))
          .withBean(AiQuestionMapper.class, () -> mock(AiQuestionMapper.class))
          .withBean(Clock.class, () -> CLOCK)
          .withBean(AiQuestionRecovery.class, () -> mock(AiQuestionRecovery.class))
          .withBean(AiQuestionCleanup.class, () -> mock(AiQuestionCleanup.class))
          .withBean(AiQuestionExpiry.class, () -> mock(AiQuestionExpiry.class))
          .withBean(PreSpecChecklistMapper.class, () -> mock(PreSpecChecklistMapper.class))
          .withBean(PlatformTransactionManager.class, () -> mock(PlatformTransactionManager.class))
          .withBean(CompanyProfileService.class, () -> mock(CompanyProfileService.class))
          .withBean(BidQualificationService.class, () -> mock(BidQualificationService.class))
          .withPropertyValues("ai.worker.enabled=true")
          .withUserConfiguration(AiQuestionWorkerConfig.class);

  private ApplicationContextRunner runnerWithSummary(boolean summaryOn) {
    ApplicationContextRunner base = runner.withPropertyValues("ai.summary.enabled=" + summaryOn);
    return summaryOn ? base.withUserConfiguration(BidSummarySchedulingConfig.class) : base;
  }

  // 1
  @Test
  void 기본_예약_스레드가_막혀_있어도_AI_질문_작업자는_대기_질문을_조회한다() {
    runner.run(
        ctx -> {
          assertThat(ctx).hasNotFailed();
          ThreadPoolTaskScheduler defaultScheduler =
              ctx.getBean("taskScheduler", ThreadPoolTaskScheduler.class);
          AiQuestionMapper mapper = ctx.getBean(AiQuestionMapper.class);
          CountDownLatch started = new CountDownLatch(1);
          CountDownLatch release = new CountDownLatch(1);
          try {
            // Given 수집처럼 기본 스레드를 오래 잡는 작업
            defaultScheduler.execute(
                () -> {
                  started.countDown();
                  awaitQuietly(release);
                });
            assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
            clearInvocations(mapper);

            // When / Then 막힌 동안에도 작업자가 돈다
            verify(mapper, timeout(3000).atLeastOnce()).findPending(anyInt());
          } finally {
            release.countDown();
          }
        });
  }

  // 2
  @Test
  void 작업자와_만료_예약은_AI_질문_전용_스레드를_쓰도록_지정되어_있다() throws Exception {
    // Given / When
    Scheduled tick = AiQuestionWorkerJob.class.getMethod("tick").getAnnotation(Scheduled.class);
    Scheduled expire =
        AiQuestionExpiryJob.class.getMethod("expireStale").getAnnotation(Scheduled.class);

    // Then
    assertThat(List.of(tick.scheduler(), expire.scheduler()))
        .containsExactly(AI_SCHEDULER, AI_SCHEDULER);
  }

  // 2
  @Test
  void AI_질문_전용_예약_스레드_빈이_풀_2개와_이름_앞부분으로_있다() {
    runner.run(
        ctx -> {
          assertThat(ctx).hasBean(AI_SCHEDULER);
          ThreadPoolTaskScheduler scheduler =
              ctx.getBean(AI_SCHEDULER, ThreadPoolTaskScheduler.class);
          assertThat(scheduler.getScheduledThreadPoolExecutor().getCorePoolSize()).isEqualTo(2);
          assertThat(scheduler.getThreadNamePrefix()).isEqualTo(AI_THREAD_PREFIX);
        });
  }

  // 3
  @ParameterizedTest(name = "요약 켬={0}")
  @ValueSource(booleans = {false, true})
  void AI_질문_작업자를_켜도_기본_예약_스레드는_풀_1개로_남는다(boolean summaryOn) {
    runnerWithSummary(summaryOn)
        .run(
            ctx -> {
              assertThat(ctx).hasNotFailed();
              assertThat(ctx).hasBean("taskScheduler");
              assertThat(
                      ctx.getBean("taskScheduler", ThreadPoolTaskScheduler.class)
                          .getScheduledThreadPoolExecutor()
                          .getCorePoolSize())
                  .isEqualTo(1);
            });
  }

  // 3
  @ParameterizedTest(name = "요약 켬={0}")
  @ValueSource(booleans = {false, true})
  void 기본_예약_스레드와_AI_질문_전용_스레드는_서로_다른_빈이다(boolean summaryOn) {
    runnerWithSummary(summaryOn)
        .run(
            ctx -> {
              assertThat(ctx).hasBean("taskScheduler");
              assertThat(ctx).hasBean(AI_SCHEDULER);
              assertThat(ctx.getBean(AI_SCHEDULER)).isNotSameAs(ctx.getBean("taskScheduler"));
            });
  }

  // 3
  @ParameterizedTest(name = "요약 켬={0}")
  @ValueSource(booleans = {false, true})
  void 스레드를_지정하지_않은_예약_작업은_기본_예약_스레드에서_돈다(boolean summaryOn) {
    runnerWithSummary(summaryOn)
        .withBean(UnassignedProbe.class, UnassignedProbe::new)
        .run(
            ctx -> {
              UnassignedProbe probe = ctx.getBean(UnassignedProbe.class);
              assertThat(probe.ran.await(5, TimeUnit.SECONDS)).isTrue();
              assertThat(probe.threadName)
                  .doesNotStartWith(AI_THREAD_PREFIX)
                  .startsWith(
                      ctx.getBean("taskScheduler", ThreadPoolTaskScheduler.class)
                          .getThreadNamePrefix());
            });
  }

  // 3
  @ParameterizedTest
  @ValueSource(
      classes = {
        BidCollectScheduler.class,
        LimitCollectScheduler.class,
        PreSpecCollectScheduler.class
      })
  void 수집_예약은_스레드를_따로_지정하지_않는다(Class<?> collector) {
    // Given / When
    List<String> schedulers =
        Arrays.stream(collector.getDeclaredMethods())
            .map(method -> method.getAnnotation(Scheduled.class))
            .filter(scheduled -> scheduled != null)
            .map(Scheduled::scheduler)
            .toList();

    // Then
    assertThat(schedulers).containsExactly("");
  }

  private static void awaitQuietly(CountDownLatch latch) {
    try {
      latch.await(10, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  /** scheduler를 지정하지 않은 예약 작업이 어느 스레드에서 도는지 적어 둔다. */
  static class UnassignedProbe {
    final CountDownLatch ran = new CountDownLatch(1);
    volatile String threadName;

    @Scheduled(fixedDelay = 100)
    public void run() {
      threadName = Thread.currentThread().getName();
      ran.countDown();
    }
  }
}
