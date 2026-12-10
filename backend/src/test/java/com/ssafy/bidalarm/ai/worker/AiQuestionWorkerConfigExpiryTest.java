package com.ssafy.bidalarm.ai.worker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.ssafy.bidalarm.ai.worker.AiQuestionWorkerConfig.AiQuestionExpiryJob;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Scheduled;

/** FR-AI-01.20 1분마다 만료 스케줄. Spring 없이 설정 클래스를 직접 부른다. */
class AiQuestionWorkerConfigExpiryTest {

  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-12-10T01:00:00Z"), ZoneId.of("Asia/Seoul"));

  /** 호출을 세고, 첫 호출만 예외를 던질 수 있는 가짜 만료. */
  static class FakeExpiry extends AiQuestionExpiry {
    final RuntimeException firstError;
    int calls;
    int changedTotal;

    FakeExpiry(RuntimeException firstError) {
      super(null, CLOCK);
      this.firstError = firstError;
    }

    @Override
    public int expire() {
      calls++;
      if (calls == 1 && firstError != null) {
        throw firstError;
      }
      changedTotal += 1;
      return 1;
    }
  }

  // 8
  @Test
  void 만료가_첫_호출에서_예외를_던져도_밖으로_안_나오고_다음_호출은_정상이다() {
    // Given 첫 호출은 예외, 둘째는 정상인 만료
    FakeExpiry expiry = new FakeExpiry(new RuntimeException("DB 오류"));
    AiQuestionExpiryJob job = new AiQuestionWorkerConfig().aiQuestionExpiryJob(expiry);

    // When
    assertThatCode(job::expireStale).doesNotThrowAnyException();
    job.expireStale();

    // Then
    assertThat(expiry.calls).isEqualTo(2);
    assertThat(expiry.changedTotal).isEqualTo(1);
  }

  // 9
  @Test
  void 만료_스케줄_메서드는_60초_fixedDelay로_예약된다() throws Exception {
    // Given
    var method = AiQuestionExpiryJob.class.getMethod("expireStale");

    // When
    Scheduled scheduled = method.getAnnotation(Scheduled.class);

    // Then
    assertThat(scheduled).isNotNull();
    assertThat(scheduled.fixedDelay()).isEqualTo(60000L);
  }
}
