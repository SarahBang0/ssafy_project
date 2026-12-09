package com.ssafy.bidalarm.bid.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.ssafy.bidalarm.bid.service.BidChangeNoteRound;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.scheduling.annotation.Scheduled;

/** FR-AI-06.4 케이스 8~9. 변경 해설 만들기 정기 실행. */
@ExtendWith(OutputCaptureExtension.class)
class BidChangeNoteSchedulerTest {

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withBean(BidChangeNoteRound.class, () -> mock(BidChangeNoteRound.class))
          .withUserConfiguration(BidChangeNoteScheduler.class);

  // 8
  @Test
  void ai_changenote_enabled가_true면_스케줄러_빈이_있다() {
    runner
        .withPropertyValues("ai.changenote.enabled=true")
        .run(ctx -> assertThat(ctx).hasSingleBean(BidChangeNoteScheduler.class));
  }

  // 8
  @Test
  void ai_changenote_enabled가_false면_스케줄러_빈이_없다() {
    runner
        .withPropertyValues("ai.changenote.enabled=false")
        .run(ctx -> assertThat(ctx).doesNotHaveBean(BidChangeNoteScheduler.class));
  }

  // 9
  @Test
  void 회차가_예외를_던져도_run은_던지지_않고_WARN_한_줄을_남기고_다음_run에서_다시_부른다(CapturedOutput output) {
    // Given
    BidChangeNoteRound round = mock(BidChangeNoteRound.class);
    doThrow(new RuntimeException("해설 회차 실패")).when(round).runOnce();
    BidChangeNoteScheduler scheduler = new BidChangeNoteScheduler(round);

    // When
    assertThatCode(scheduler::run).doesNotThrowAnyException();

    // Then
    long warnLines =
        Arrays.stream(output.getAll().split("\\R"))
            .filter(line -> line.contains("WARN") && line.contains("해설 회차 실패"))
            .count();
    assertThat(warnLines).isEqualTo(1);
    assertThatCode(scheduler::run).doesNotThrowAnyException();
    verify(round, times(2)).runOnce();
  }

  // 9
  @Test
  void run은_5분_간격_설정값을_읽는다() throws Exception {
    // Given / When
    Scheduled scheduled =
        BidChangeNoteScheduler.class.getMethod("run").getAnnotation(Scheduled.class);

    // Then
    assertThat(scheduled).isNotNull();
    assertThat(scheduled.fixedDelayString()).isEqualTo("${ai.changenote.fixed-delay:300000}");
  }

  // 9
  @Test
  void run은_처음_1분_뒤에_시작한다() throws Exception {
    // Given / When
    Scheduled scheduled =
        BidChangeNoteScheduler.class.getMethod("run").getAnnotation(Scheduled.class);

    // Then
    assertThat(scheduled).isNotNull();
    assertThat(scheduled.initialDelay()).isEqualTo(60000L);
  }
}
