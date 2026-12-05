package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.bid.mapper.BidChangeMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** FR-DATA-06.5 일괄 계산 중 한 공고가 실패해도 나머지를 계산하고 로그를 남긴다. 가짜 Updater 단위 테스트. */
@ExtendWith(OutputCaptureExtension.class)
class BidChangeBackfillLogTest {

  private final BidChangeMapper mapper = mock(BidChangeMapper.class);
  private final BidChangeUpdater updater = mock(BidChangeUpdater.class);
  private final BidChangeBackfill backfill =
      new BidChangeBackfill(mapper, new BidChangeBatch(updater));

  private void givenThreeBidsAndSecondFails() {
    when(mapper.findBidNosWithMultipleOrds()).thenReturn(List.of("A-NO", "B-NO", "C-NO"));
    doThrow(new IllegalStateException("계산 실패")).when(updater).update("B-NO");
  }

  // 케이스 3
  @Test
  void 하나의_계산이_예외여도_나머지_공고를_계산한다() {
    // Given
    givenThreeBidsAndSecondFails();

    // When
    backfill.run();

    // Then
    verify(updater).update("A-NO");
    verify(updater).update("B-NO");
    verify(updater).update("C-NO");
  }

  // 케이스 3
  @Test
  void 실패한_공고번호가_ERROR_로그에_남는다(CapturedOutput output) {
    // Given
    givenThreeBidsAndSecondFails();

    // When
    backfill.run();

    // Then
    List<String> errorLines =
        output.getAll().lines().filter(line -> line.contains(" ERROR ")).toList();
    assertThat(errorLines).hasSize(1);
    assertThat(errorLines.get(0)).contains("B-NO");
  }

  // 케이스 3
  @Test
  void 끝에_대상_수와_실패_수가_든_INFO_한_줄이_남는다(CapturedOutput output) {
    // Given
    givenThreeBidsAndSecondFails();

    // When
    backfill.run();

    // Then
    List<String> infoLines =
        output.getAll().lines().filter(line -> line.contains("변경 내역 계산 완료")).toList();
    assertThat(infoLines).hasSize(1);
    assertThat(infoLines.get(0)).contains(" INFO ").contains("대상 3, 실패 1");
  }
}
