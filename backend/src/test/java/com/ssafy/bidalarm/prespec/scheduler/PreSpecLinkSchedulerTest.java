package com.ssafy.bidalarm.prespec.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.ssafy.bidalarm.prespec.service.PreSpecLinkService;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.scheduling.annotation.Scheduled;

/** FR-DATA-10.3 연결 서비스 정기 실행. */
@ExtendWith(OutputCaptureExtension.class)
class PreSpecLinkSchedulerTest {

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withBean(PreSpecLinkService.class, () -> mock(PreSpecLinkService.class))
          .withUserConfiguration(PreSpecLinkScheduler.class);

  // 10.3-1
  @Test
  void run을_부르면_연결_서비스를_한_번_부른다() {
    // Given
    PreSpecLinkService service = mock(PreSpecLinkService.class);
    PreSpecLinkScheduler scheduler = new PreSpecLinkScheduler(service);

    // When
    scheduler.run();

    // Then
    verify(service, times(1)).link();
  }

  // 10.3-2
  @Test
  void 서비스가_예외여도_run은_던지지_않고_WARN_한_줄을_남기고_다음_run에서_다시_부른다(CapturedOutput output) {
    // Given
    PreSpecLinkService service = mock(PreSpecLinkService.class);
    doThrow(new RuntimeException("연결 실패")).when(service).link();
    PreSpecLinkScheduler scheduler = new PreSpecLinkScheduler(service);

    // When
    assertThatCode(scheduler::run).doesNotThrowAnyException();

    // Then
    long warnLines =
        Arrays.stream(output.getAll().split("\\R"))
            .filter(line -> line.contains("WARN") && line.contains("연결 실패"))
            .count();
    assertThat(warnLines).isEqualTo(1);
    assertThatCode(scheduler::run).doesNotThrowAnyException();
    verify(service, times(2)).link();
  }

  // 10.3-3
  @Test
  void run은_cron과_zone이_KST_짝수_시_20분으로_설정되어_있다() throws Exception {
    // Given / When
    Scheduled scheduled =
        PreSpecLinkScheduler.class.getMethod("run").getAnnotation(Scheduled.class);

    // Then
    assertThat(scheduled).isNotNull();
    assertThat(scheduled.cron()).isEqualTo("0 20 0/2 * * *");
    assertThat(scheduled.zone()).isEqualTo("Asia/Seoul");
  }

  // 10.3-4
  @Test
  void enabled가_false면_스케줄러_빈이_없다() {
    // Given / When / Then
    runner
        .withPropertyValues("collect.schedule.enabled=false")
        .run(ctx -> assertThat(ctx).doesNotHaveBean(PreSpecLinkScheduler.class));
  }

  // 10.3-4
  @Test
  void enabled가_true면_스케줄러_빈이_있다() {
    // Given / When / Then
    runner
        .withPropertyValues("collect.schedule.enabled=true")
        .run(ctx -> assertThat(ctx).hasSingleBean(PreSpecLinkScheduler.class));
  }
}
