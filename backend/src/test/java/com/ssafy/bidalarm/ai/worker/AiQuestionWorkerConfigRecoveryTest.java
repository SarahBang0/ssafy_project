package com.ssafy.bidalarm.ai.worker;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** FR-AI-01.12 작업자 빈을 만들 때 복구가 먼저 불리는지. Spring 없이 설정 클래스를 직접 부른다. */
class AiQuestionWorkerConfigRecoveryTest {

  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-12-07T01:00:00Z"), ZoneId.of("Asia/Seoul"));

  /** 호출을 기록하고, 원하면 예외를 던지는 가짜 복구. */
  static class FakeRecovery extends AiQuestionRecovery {
    final List<String> events;
    final RuntimeException error;
    int calls;

    FakeRecovery(List<String> events, RuntimeException error) {
      super(null, CLOCK);
      this.events = events;
      this.error = error;
    }

    @Override
    public int recover() {
      calls++;
      events.add("recover");
      if (error != null) {
        throw error;
      }
      return 0;
    }
  }

  // 4
  @Test
  void 작업자_빈을_만들_때_복구가_정확히_한_번_작업자_반환_전에_불린다() {
    // Given 호출 순서를 기록하는 가짜 복구
    List<String> events = new ArrayList<>();
    FakeRecovery recovery = new FakeRecovery(events, null);

    // When
    AiQuestionWorker worker =
        new AiQuestionWorkerConfig().aiQuestionWorker(null, null, CLOCK, null, recovery);
    events.add("created");

    // Then
    assertThat(worker).isNotNull();
    assertThat(recovery.calls).isEqualTo(1);
    assertThat(events).containsExactly("recover", "created");
  }

  // 5
  @Test
  void 복구가_예외를_던져도_밖으로_안_나오고_작업자는_만들어진다() {
    // Given 예외를 던지는 가짜 복구
    FakeRecovery recovery = new FakeRecovery(new ArrayList<>(), new RuntimeException("DB 오류"));

    // When
    AiQuestionWorker worker =
        new AiQuestionWorkerConfig().aiQuestionWorker(null, null, CLOCK, null, recovery);

    // Then
    assertThat(worker).isNotNull();
    assertThat(recovery.calls).isEqualTo(1);
  }
}
