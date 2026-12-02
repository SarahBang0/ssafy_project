package com.ssafy.bidalarm.bid.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.ssafy.bidalarm.bid.service.CollectLogRecorder;
import java.time.Clock;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** FR-DATA-05.8 정리 러너는 세 플래그 중 하나라도 켜지면 빈이 있고, 모두 꺼지면 없다. */
class CollectLogCleanupRunnerConditionTest {

  private static final String SCHEDULE = "collect.schedule.enabled";
  private static final String BID_INITIAL = "collect.initial-load.enabled";
  private static final String PRE_SPEC_INITIAL = "collect.initial-load.prespec.enabled";

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withBean(CollectLogRecorder.class, () -> mock(CollectLogRecorder.class))
          .withBean(Clock.class, () -> Clock.system(ZoneId.of("Asia/Seoul")))
          .withUserConfiguration(CollectLogCleanupRunner.class);

  private void assertOnOnlyWith(String flag) {
    // 플래그 하나만 켬 → 있음, 모두 끔 → 없음 (조건이 실제로 켜고 끄는지 함께 본다)
    contextRunner
        .withPropertyValues(flag + "=true")
        .run(ctx -> assertThat(ctx).hasSingleBean(CollectLogCleanupRunner.class));
    contextRunner
        .withPropertyValues(
            SCHEDULE + "=false", BID_INITIAL + "=false", PRE_SPEC_INITIAL + "=false")
        .run(ctx -> assertThat(ctx).doesNotHaveBean(CollectLogCleanupRunner.class));
  }

  // 05.8-4 ①
  @Test
  void 정기_수집_플래그만_켜도_정리_빈이_있다() {
    // Given / When / Then
    assertOnOnlyWith(SCHEDULE);
  }

  // 05.8-4 ①
  @Test
  void 공고_초기_적재_플래그만_켜도_정리_빈이_있다() {
    // Given / When / Then
    assertOnOnlyWith(BID_INITIAL);
  }

  // 05.8-4 ①
  @Test
  void 사전규격_초기_적재_플래그만_켜도_정리_빈이_있다() {
    // Given / When / Then
    assertOnOnlyWith(PRE_SPEC_INITIAL);
  }

  // 05.8-4 ②
  @Test
  void 플래그_설정이_없으면_정리_빈이_없다() {
    // Given: 플래그 없음
    // When / Then
    contextRunner.run(ctx -> assertThat(ctx).doesNotHaveBean(CollectLogCleanupRunner.class));
  }

  // 05.8-4 ②
  @Test
  void 세_플래그가_모두_false이면_정리_빈이_없다() {
    // Given
    // When / Then
    contextRunner
        .withPropertyValues(
            SCHEDULE + "=false", BID_INITIAL + "=false", PRE_SPEC_INITIAL + "=false")
        .run(ctx -> assertThat(ctx).doesNotHaveBean(CollectLogCleanupRunner.class));
  }
}
