package com.ssafy.bidalarm.agency.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.agency.mapper.AgencyMapper;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** FR-REVIEW-01.5 케이스 8 (넣은 수 INFO 로그). */
@ExtendWith(OutputCaptureExtension.class)
class AgencyBackfillTest {

  // 8-b
  @Test
  void 채운_뒤_넣은_수를_INFO_로그_한_줄로_남긴다(CapturedOutput output) {
    // Given
    AgencyMapper mapper = mock(AgencyMapper.class);
    when(mapper.fillFromNotices()).thenReturn(37);

    // When
    int inserted = new AgencyBackfill(mapper).run();

    // Then
    assertThat(inserted).isEqualTo(37);
    long lines =
        Arrays.stream(output.getAll().split("\\R"))
            .filter(l -> l.contains("INFO") && l.contains("AgencyBackfill") && l.contains("37"))
            .count();
    assertThat(lines).isEqualTo(1);
  }
}
