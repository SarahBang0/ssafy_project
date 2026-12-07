package com.ssafy.bidalarm.ai.worker;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.ai.worker.AiQuestionWorkerConfig.AiQuestionCleanupJob;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Scheduled;

/** FR-AI-01.10 켤 때 정리와 매일 정리 스케줄. Spring 없이 설정 클래스를 직접 부른다. */
class AiQuestionWorkerConfigCleanupTest {

  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-12-07T01:00:00Z"), ZoneId.of("Asia/Seoul"));

  /** 호출을 세고, 원하면 예외를 던지는 가짜 정리. */
  static class FakeCleanup extends AiQuestionCleanup {
    final RuntimeException error;
    int calls;

    FakeCleanup(RuntimeException error) {
      super(null, CLOCK);
      this.error = error;
    }

    @Override
    public int cleanup() {
      calls++;
      if (error != null) {
        throw error;
      }
      return 0;
    }
  }

  // 4
  @Test
  void 정리_Job_빈을_만들_때_정리가_한_번_불린다() {
    // Given
    FakeCleanup cleanup = new FakeCleanup(null);

    // When
    AiQuestionCleanupJob job = new AiQuestionWorkerConfig().aiQuestionCleanupJob(cleanup);

    // Then
    assertThat(job).isNotNull();
    assertThat(cleanup.calls).isEqualTo(1);
  }

  // 5
  @Test
  void 정리가_예외를_던져도_밖으로_안_나오고_Job은_만들어진다() {
    // Given
    FakeCleanup cleanup = new FakeCleanup(new RuntimeException("DB 오류"));

    // When
    AiQuestionCleanupJob job = new AiQuestionWorkerConfig().aiQuestionCleanupJob(cleanup);

    // Then
    assertThat(job).isNotNull();
    assertThat(cleanup.calls).isEqualTo(1);
  }

  // 6
  @Test
  void 매일_정리_메서드는_서울_자정_cron으로_예약된다() throws Exception {
    // Given
    var method = AiQuestionCleanupJob.class.getMethod("cleanDaily");

    // When
    Scheduled scheduled = method.getAnnotation(Scheduled.class);

    // Then
    assertThat(scheduled).isNotNull();
    assertThat(scheduled.cron()).isEqualTo("0 0 0 * * *");
    assertThat(scheduled.zone()).isEqualTo("Asia/Seoul");
  }
}
