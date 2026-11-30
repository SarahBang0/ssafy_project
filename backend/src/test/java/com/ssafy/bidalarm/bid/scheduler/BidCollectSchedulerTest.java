package com.ssafy.bidalarm.bid.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import com.ssafy.bidalarm.bid.service.BidCollectRound;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;

/** FR-DATA-01.6 2시간마다 자동 실행. 설정 값·다음 실행 시각 계산·빈 등록 조건. */
class BidCollectSchedulerTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String CRON = "0 0 0/2 * * *";

  private static ZonedDateTime kst(int d, int h, int m) {
    return ZonedDateTime.of(LocalDateTime.of(2026, 11, d, h, m), KST);
  }

  @Configuration
  static class MockRoundConfig {
    static final BidCollectRound ROUND = mock(BidCollectRound.class);

    @Bean
    BidCollectRound bidCollectRound() {
      return ROUND;
    }
  }

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withUserConfiguration(
              MockRoundConfig.class, BidScheduleConfig.class, BidCollectScheduler.class);

  @Test
  void 스케줄러_run은_cron과_zone이_KST_짝수_정시로_설정되어_있다() throws Exception {
    Scheduled scheduled = BidCollectScheduler.class.getMethod("run").getAnnotation(Scheduled.class);

    assertThat(scheduled.cron()).isEqualTo("0 0 0/2 * * *");
    assertThat(scheduled.zone()).isEqualTo("Asia/Seoul");
  }

  @Test
  void KST_13시5분_다음_실행은_14시다() {
    ZonedDateTime next = CronExpression.parse(CRON).next(kst(30, 13, 5));

    assertThat(next).isEqualTo(kst(30, 14, 0));
  }

  @Test
  void KST_14시정각_다음_실행은_16시다() {
    ZonedDateTime next = CronExpression.parse(CRON).next(kst(30, 14, 0));

    assertThat(next).isEqualTo(kst(30, 16, 0));
  }

  @Test
  void KST_23시30분_다음_실행은_다음날_0시다() {
    ZonedDateTime next = CronExpression.parse(CRON).next(kst(30, 23, 30));

    assertThat(next).isEqualTo(ZonedDateTime.of(2026, 12, 1, 0, 0, 0, 0, KST));
  }

  @Test
  void UTC_기준_시각도_Asia_Seoul_zone으로_계산하면_KST_정시가_나온다() {
    ZonedDateTime base = ZonedDateTime.of(2026, 11, 30, 5, 5, 0, 0, ZoneOffset.UTC);

    ZonedDateTime next = CronExpression.parse(CRON).next(base.withZoneSameInstant(KST));

    assertThat(next.toInstant())
        .isEqualTo(ZonedDateTime.of(2026, 11, 30, 7, 0, 0, 0, ZoneOffset.UTC).toInstant());
    assertThat(next).isEqualTo(kst(30, 16, 0));
  }

  @Test
  void run을_한_번_부르면_한_회차_runOnce만_한_번_부른다() {
    BidCollectRound round = mock(BidCollectRound.class);

    new BidCollectScheduler(round).run();

    verify(round, times(1)).runOnce();
    verifyNoMoreInteractions(round);
  }

  @Test
  void 한_회차가_예외로_끝나도_run은_예외를_던지지_않고_다음_run에서_다시_부른다() {
    BidCollectRound round = mock(BidCollectRound.class);
    doThrow(new RuntimeException("수집 실패")).when(round).runOnce();
    BidCollectScheduler scheduler = new BidCollectScheduler(round);

    assertThatCode(scheduler::run).doesNotThrowAnyException();
    assertThatCode(scheduler::run).doesNotThrowAnyException();

    verify(round, times(2)).runOnce();
  }

  @Test
  void 설정이_없으면_스케줄러_빈이_없다() {
    runner.run(
        context -> {
          assertThat(context).doesNotHaveBean(BidCollectScheduler.class);
          assertThat(context).doesNotHaveBean(BidScheduleConfig.class);
        });
  }

  @Test
  void enabled가_false면_스케줄러_빈이_없다() {
    runner
        .withPropertyValues("collect.schedule.enabled=false")
        .run(
            context -> {
              assertThat(context).doesNotHaveBean(BidCollectScheduler.class);
              assertThat(context).doesNotHaveBean(BidScheduleConfig.class);
            });
  }

  @Test
  void enabled가_true면_스케줄러_빈이_있고_시작만으로_runOnce는_불리지_않는다() {
    BidCollectRound round = MockRoundConfig.ROUND;
    org.mockito.Mockito.clearInvocations(round);

    runner
        .withPropertyValues("collect.schedule.enabled=true")
        .run(
            context -> {
              assertThat(context).hasSingleBean(BidCollectScheduler.class);
              verifyNoInteractions(round);
            });
  }
}
