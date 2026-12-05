package com.ssafy.bidalarm.agency.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.agency.service.AgencyBackfill;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;

/** FR-REVIEW-01.5 케이스 8·9 (앱 시작 러너). */
@ExtendWith(OutputCaptureExtension.class)
class AgencyBackfillRunnerTest {

  // 8-a
  @Test
  void 앱이_시작되면_채우기를_한_번_부른다() {
    // Given
    AgencyBackfill backfill = mock(AgencyBackfill.class);

    // When
    new AgencyBackfillRunner(backfill).run(null);

    // Then
    verify(backfill, times(1)).run();
  }

  // 9
  @Test
  void 채우기가_예외여도_밖으로_나오지_않고_ERROR_로그_한_줄을_남긴다(CapturedOutput output) {
    // Given
    AgencyBackfill backfill = mock(AgencyBackfill.class);
    when(backfill.run()).thenThrow(new DataIntegrityViolationException("채우기 DB 오류"));

    // When / Then
    assertThatCode(() -> new AgencyBackfillRunner(backfill).run(null)).doesNotThrowAnyException();
    long lines =
        Arrays.stream(output.getAll().split("\\R"))
            .filter(l -> l.contains("ERROR") && l.contains("채우기 DB 오류"))
            .count();
    assertThat(lines).isEqualTo(1);
  }
}
