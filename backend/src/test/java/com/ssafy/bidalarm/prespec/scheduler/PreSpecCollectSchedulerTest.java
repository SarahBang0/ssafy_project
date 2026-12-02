package com.ssafy.bidalarm.prespec.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.ssafy.bidalarm.bid.scheduler.BidCollectScheduler;
import com.ssafy.bidalarm.bid.service.BidCollectRound;
import com.ssafy.bidalarm.prespec.service.PreSpecCollectRound;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;

/** FR-DATA-09.5 2시간마다 자동 실행. 설정 값·다음 실행 시각 계산·빈 등록 조건·예외 삼킴. */
@ExtendWith(OutputCaptureExtension.class)
class PreSpecCollectSchedulerTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String CRON = "0 0 0/2 * * *";

  private static ZonedDateTime kst(int d, int h, int m) {
    return ZonedDateTime.of(LocalDateTime.of(2026, 12, d, h, m), KST);
  }

  @Configuration
  static class MockRoundConfig {
    static final PreSpecCollectRound ROUND = mock(PreSpecCollectRound.class);

    @Bean
    PreSpecCollectRound preSpecCollectRound() {
      return ROUND;
    }
  }

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withUserConfiguration(MockRoundConfig.class, PreSpecCollectScheduler.class);

  // 케이스 10: 설정 값
  @Test
  void run은_cron과_zone이_KST_짝수_정시로_설정되어_있다() throws Exception {
    Scheduled scheduled =
        PreSpecCollectScheduler.class.getMethod("run").getAnnotation(Scheduled.class);

    assertThat(scheduled.cron()).isEqualTo(CRON);
    assertThat(scheduled.zone()).isEqualTo("Asia/Seoul");
  }

  // 케이스 10: 다음 실행 시각
  @Test
  void KST_13시5분_다음_실행은_14시다() {
    ZonedDateTime next = CronExpression.parse(CRON).next(kst(2, 13, 5));

    assertThat(next).isEqualTo(kst(2, 14, 0));
  }

  // 케이스 10: 다음 실행 시각
  @Test
  void KST_23시30분_다음_실행은_다음날_0시다() {
    ZonedDateTime next = CronExpression.parse(CRON).next(kst(2, 23, 30));

    assertThat(next).isEqualTo(kst(3, 0, 0));
  }

  // 케이스 10: 플래그
  @Test
  void 설정이_없으면_스케줄러_빈이_없다() {
    runner.run(context -> assertThat(context).doesNotHaveBean(PreSpecCollectScheduler.class));
  }

  // 케이스 10: 플래그
  @Test
  void enabled가_false면_스케줄러_빈이_없다() {
    runner
        .withPropertyValues("collect.schedule.enabled=false")
        .run(context -> assertThat(context).doesNotHaveBean(PreSpecCollectScheduler.class));
  }

  // 케이스 10: 플래그, 기동 즉시 실행 없음
  @Test
  void enabled가_true면_스케줄러_빈이_있고_시작만으로_runOnce는_불리지_않는다() {
    PreSpecCollectRound round = MockRoundConfig.ROUND;
    clearInvocations(round);

    runner
        .withPropertyValues("collect.schedule.enabled=true")
        .run(
            context -> {
              assertThat(context).hasSingleBean(PreSpecCollectScheduler.class);
              verifyNoInteractions(round);
            });
  }

  // 케이스 10: 실행
  @Test
  void run을_부르면_한_회차_runOnce를_한_번_부른다() {
    PreSpecCollectRound round = mock(PreSpecCollectRound.class);

    new PreSpecCollectScheduler(round).run();

    verify(round, times(1)).runOnce();
  }

  // 케이스 10: 예외 삼킴
  @Test
  void 회차가_예외여도_run은_던지지_않고_WARN을_남기고_다음_run에서_다시_부른다(CapturedOutput output) {
    PreSpecCollectRound round = mock(PreSpecCollectRound.class);
    doThrow(new RuntimeException("수집 실패")).when(round).runOnce();
    PreSpecCollectScheduler scheduler = new PreSpecCollectScheduler(round);

    assertThatCode(scheduler::run).doesNotThrowAnyException();
    assertThatCode(scheduler::run).doesNotThrowAnyException();

    verify(round, times(2)).runOnce();
    assertThat(output.getAll()).contains("WARN").contains("수집 실패");
  }

  // 케이스 10: 공고 회차 예외와 독립
  @Test
  void 공고_회차가_예외여도_사전규격_회차는_실행된다() {
    BidCollectRound bidRound = mock(BidCollectRound.class);
    doThrow(new RuntimeException("공고 실패")).when(bidRound).runOnce();
    PreSpecCollectRound preSpecRound = mock(PreSpecCollectRound.class);

    new BidCollectScheduler(bidRound).run();
    new PreSpecCollectScheduler(preSpecRound).run();

    verify(preSpecRound, times(1)).runOnce();
  }
}
