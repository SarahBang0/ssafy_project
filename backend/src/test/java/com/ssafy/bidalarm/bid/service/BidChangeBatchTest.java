package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** FR-DATA-06.4 공고번호 여러 개를 하나씩 계산. 가짜 Updater 단위 테스트. */
@ExtendWith(OutputCaptureExtension.class)
class BidChangeBatchTest {

  private final BidChangeUpdater updater = mock(BidChangeUpdater.class);
  private final BidChangeBatch batch = new BidChangeBatch(updater);

  // 4
  @Test
  void 하나의_계산이_예외여도_나머지를_계산하고_실패한_공고_수를_돌려준다() {
    // Given
    doThrow(new IllegalStateException("계산 실패")).when(updater).update("B-NO");

    // When
    int failed = batch.updateAll(List.of("A-NO", "B-NO", "C-NO"));

    // Then
    assertThat(failed).isEqualTo(1);
    verify(updater).update("A-NO");
    verify(updater).update("B-NO");
    verify(updater).update("C-NO");
  }

  // 4
  @Test
  void 실패한_공고번호가_든_ERROR_로그가_정확히_한_줄_남는다(CapturedOutput output) {
    // Given
    doThrow(new IllegalStateException("계산 실패")).when(updater).update("B-NO");

    // When
    batch.updateAll(List.of("A-NO", "B-NO", "C-NO"));

    // Then
    List<String> errorLines =
        output.getAll().lines().filter(line -> line.contains(" ERROR ")).toList();
    assertThat(errorLines).hasSize(1);
    assertThat(errorLines.get(0)).contains("B-NO");
  }
}
