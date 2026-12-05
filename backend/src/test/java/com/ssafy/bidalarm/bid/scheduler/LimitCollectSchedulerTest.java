package com.ssafy.bidalarm.bid.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.ssafy.bidalarm.bid.service.BidCollectRound;
import com.ssafy.bidalarm.bid.service.LimitCollectRound;
import com.ssafy.bidalarm.prespec.scheduler.PreSpecCollectScheduler;
import com.ssafy.bidalarm.prespec.service.PreSpecCollectRound;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.Scheduled;

/** FR-DATA-07.5 2시간마다 제한 수집. 설정 값·빈 등록 조건·예외 삼킴·다른 회차와 독립. */
@ExtendWith(OutputCaptureExtension.class)
class LimitCollectSchedulerTest {

  @Configuration
  static class MockRoundConfig {
    @Bean
    LimitCollectRound limitCollectRound() {
      return mock(LimitCollectRound.class);
    }
  }

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withUserConfiguration(MockRoundConfig.class, LimitCollectScheduler.class);

  // 07.5-7 ①
  @Test
  void run은_cron과_zone이_KST_짝수_정시로_설정되어_있다() throws Exception {
    Scheduled scheduled =
        LimitCollectScheduler.class.getMethod("run").getAnnotation(Scheduled.class);

    assertThat(scheduled).isNotNull();
    assertThat(scheduled.cron()).isEqualTo("0 0 0/2 * * *");
    assertThat(scheduled.zone()).isEqualTo("Asia/Seoul");
  }

  // 07.5-7 ②
  @Test
  void 설정이_없으면_스케줄러_빈이_없다() {
    runner.run(context -> assertThat(context).doesNotHaveBean(LimitCollectScheduler.class));
  }

  // 07.5-7 ②
  @Test
  void enabled가_false면_스케줄러_빈이_없다() {
    runner
        .withPropertyValues("collect.schedule.enabled=false")
        .run(context -> assertThat(context).doesNotHaveBean(LimitCollectScheduler.class));
  }

  // 07.5-7 ③
  @Test
  void 회차가_예외여도_run은_던지지_않고_WARN_한_줄을_남기고_다음_run에서_다시_부른다(CapturedOutput output) {
    // Given
    LimitCollectRound round = mock(LimitCollectRound.class);
    doThrow(new RuntimeException("제한 수집 실패")).when(round).runOnce();
    LimitCollectScheduler scheduler = new LimitCollectScheduler(round);

    // When
    assertThatCode(scheduler::run).doesNotThrowAnyException();

    // Then
    long warnLines =
        Arrays.stream(output.getAll().split("\\R"))
            .filter(line -> line.contains("WARN") && line.contains("제한 수집 실패"))
            .count();
    assertThat(warnLines).isEqualTo(1);
    assertThatCode(scheduler::run).doesNotThrowAnyException();
    verify(round, times(2)).runOnce();
  }

  // 07.5-7 ④
  @Test
  void 공고_회차가_예외여도_제한_회차는_실행된다() {
    BidCollectRound bidRound = mock(BidCollectRound.class);
    doThrow(new RuntimeException("공고 실패")).when(bidRound).runOnce();
    LimitCollectRound limitRound = mock(LimitCollectRound.class);

    new BidCollectScheduler(bidRound).run();
    new LimitCollectScheduler(limitRound).run();

    verify(limitRound, times(1)).runOnce();
  }

  // 07.5-7 ④
  @Test
  void 사전규격_회차가_예외여도_제한_회차는_실행된다() {
    PreSpecCollectRound preSpecRound = mock(PreSpecCollectRound.class);
    doThrow(new RuntimeException("사전규격 실패")).when(preSpecRound).runOnce();
    LimitCollectRound limitRound = mock(LimitCollectRound.class);

    new PreSpecCollectScheduler(preSpecRound).run();
    new LimitCollectScheduler(limitRound).run();

    verify(limitRound, times(1)).runOnce();
  }

  // 07.5-7 ④ 반대
  @Test
  void 제한_회차가_예외여도_공고와_사전규격_회차는_실행된다() {
    LimitCollectRound limitRound = mock(LimitCollectRound.class);
    doThrow(new RuntimeException("제한 실패")).when(limitRound).runOnce();
    BidCollectRound bidRound = mock(BidCollectRound.class);
    PreSpecCollectRound preSpecRound = mock(PreSpecCollectRound.class);

    new LimitCollectScheduler(limitRound).run();
    new BidCollectScheduler(bidRound).run();
    new PreSpecCollectScheduler(preSpecRound).run();

    verify(bidRound, times(1)).runOnce();
    verify(preSpecRound, times(1)).runOnce();
  }
}
