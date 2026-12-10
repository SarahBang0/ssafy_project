package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidChange;
import com.ssafy.bidalarm.bid.domain.BidChangeRow;
import com.ssafy.bidalarm.bid.domain.BidChangeStep;
import com.ssafy.bidalarm.bid.domain.BidChangeType;
import com.ssafy.bidalarm.bid.domain.BidOrdRow;
import com.ssafy.bidalarm.bid.domain.BidStatus;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class BidChangeTimelineAssemblerTest {

  private static final LocalDateTime T000 = LocalDateTime.of(2026, 9, 21, 9, 0);
  private static final LocalDateTime T001 = LocalDateTime.of(2026, 10, 16, 10, 30);
  private static final LocalDateTime T002 = LocalDateTime.of(2026, 10, 20, 14, 0);

  private final BidChangeTimelineAssembler assembler = new BidChangeTimelineAssembler();

  private static BidOrdRow ord(String ord, BidStatus status, LocalDateTime at) {
    return new BidOrdRow(ord, status, at);
  }

  private static BidOrdRow active(String ord, LocalDateTime at) {
    return ord(ord, BidStatus.ACTIVE, at);
  }

  private static BidChangeRow row(
      String ord, String prev, BidChangeType type, String oldV, String newV, LocalDateTime at) {
    return new BidChangeRow(ord, prev, type, oldV, newV, at);
  }

  private static BidChange change(BidChangeType type, String oldV, String newV) {
    return new BidChange(type, oldV, newV);
  }

  @Test
  void 변경_행이_있는_차수는_등록시각과_앞차수를_가진_묶음_하나가_된다() {
    // Given
    List<BidOrdRow> ords = List.of(active("000", T000), active("001", T001));
    List<BidChangeRow> rows =
        List.of(
            row("001", "000", BidChangeType.CLOSE_AT, "2026-10-20T10:00", "2026-11-11T10:00", T001),
            row("001", "000", BidChangeType.OPEN_AT, "2026-10-20T11:00", "2026-11-11T11:00", T001),
            row("001", "000", BidChangeType.ATTACHMENT_REMOVED, "a.hwp", null, T001),
            row("001", "000", BidChangeType.ATTACHMENT_REMOVED, "b.hwp", null, T001),
            row("001", "000", BidChangeType.ATTACHMENT_REMOVED, "c.pdf", null, T001),
            row("001", "000", BidChangeType.ATTACHMENT_ADDED, null, "d.hwp", T001));

    // When
    List<BidChangeStep> steps = assembler.assemble(rows, ords);

    // Then
    assertThat(steps).hasSize(1);
    BidChangeStep s = steps.get(0);
    assertThat(s.bidNoticeOrd()).isEqualTo("001");
    assertThat(s.prevBidOrd()).isEqualTo("000");
    assertThat(s.changedAt()).isEqualTo(T001);
    assertThat(s.changes())
        .containsExactly(
            change(BidChangeType.CLOSE_AT, "2026-10-20T10:00", "2026-11-11T10:00"),
            change(BidChangeType.OPEN_AT, "2026-10-20T11:00", "2026-11-11T11:00"),
            change(BidChangeType.ATTACHMENT_REMOVED, "a.hwp", null),
            change(BidChangeType.ATTACHMENT_REMOVED, "b.hwp", null),
            change(BidChangeType.ATTACHMENT_REMOVED, "c.pdf", null),
            change(BidChangeType.ATTACHMENT_ADDED, null, "d.hwp"));
  }

  @Test
  void 변경_행이_없는_정정공고도_빈_changes_묶음_하나가_된다() {
    // Given
    List<BidOrdRow> ords = List.of(active("000", T000), active("001", T001));

    // When
    List<BidChangeStep> steps = assembler.assemble(List.of(), ords);

    // Then
    assertThat(steps).hasSize(1);
    assertThat(steps.get(0).bidNoticeOrd()).isEqualTo("001");
    assertThat(steps.get(0).prevBidOrd()).isEqualTo("000");
    assertThat(steps.get(0).changes()).isEmpty();
  }

  @Test
  void 차수가_셋이고_행이_없으면_묶음_둘이_각각_바로_앞_차수를_가리킨다() {
    // Given
    List<BidOrdRow> ords = List.of(active("000", T000), active("001", T001), active("002", T002));

    // When
    List<BidChangeStep> steps = assembler.assemble(List.of(), ords);

    // Then
    assertThat(steps).extracting(BidChangeStep::bidNoticeOrd).containsExactly("001", "002");
    assertThat(steps).extracting(BidChangeStep::prevBidOrd).containsExactly("000", "001");
    assertThat(steps).allSatisfy(s -> assertThat(s.changes()).isEmpty());
  }

  @Test
  void 행이_마지막_차수에만_있으면_앞_차수_묶음은_빈_changes다() {
    // Given
    List<BidOrdRow> ords = List.of(active("000", T000), active("001", T001), active("002", T002));
    List<BidChangeRow> rows =
        List.of(row("002", "001", BidChangeType.TITLE, "옛 공고명", "새 공고명", T002));

    // When
    List<BidChangeStep> steps = assembler.assemble(rows, ords);

    // Then
    assertThat(steps).hasSize(2);
    assertThat(steps.get(0).bidNoticeOrd()).isEqualTo("001");
    assertThat(steps.get(0).changes()).isEmpty();
    assertThat(steps.get(1).bidNoticeOrd()).isEqualTo("002");
    assertThat(steps.get(1).changes())
        .containsExactly(change(BidChangeType.TITLE, "옛 공고명", "새 공고명"));
  }

  @Test
  void 차수_하나뿐인_공고는_묶음이_없다_000() {
    // Given
    List<BidOrdRow> ords = List.of(active("000", T000));

    // When / Then
    assertThat(assembler.assemble(List.of(), ords)).isEmpty();
  }

  @Test
  void 차수_하나뿐인_공고는_묶음이_없다_001만_있는_공고() {
    // Given (R26BK01774291)
    List<BidOrdRow> ords = List.of(active("001", T001));

    // When / Then
    assertThat(assembler.assemble(List.of(), ords)).isEmpty();
  }

  @Test
  void 취소공고만_더_있는_공고는_묶음이_없다() {
    // Given
    List<BidOrdRow> ords = List.of(active("000", T000), ord("001", BidStatus.CANCELED, T001));

    // When / Then
    assertThat(assembler.assemble(List.of(), ords)).isEmpty();
  }

  @Test
  void 취소공고_차수는_건너뛰고_그_다음_정정공고가_취소_앞_차수를_앞으로_한다() {
    // Given
    List<BidOrdRow> ords =
        List.of(active("000", T000), ord("001", BidStatus.CANCELED, T001), active("002", T002));

    // When
    List<BidChangeStep> steps = assembler.assemble(List.of(), ords);

    // Then
    assertThat(steps).hasSize(1);
    assertThat(steps.get(0).bidNoticeOrd()).isEqualTo("002");
    assertThat(steps.get(0).prevBidOrd()).isEqualTo("000");
  }

  @Test
  void 중간_차수가_빠진_000_002는_묶음_002_하나이고_앞_차수는_000이다() {
    // Given
    List<BidOrdRow> ords = List.of(active("000", T000), active("002", T002));

    // When
    List<BidChangeStep> steps = assembler.assemble(List.of(), ords);

    // Then
    assertThat(steps).hasSize(1);
    assertThat(steps.get(0).bidNoticeOrd()).isEqualTo("002");
    assertThat(steps.get(0).prevBidOrd()).isEqualTo("000");
  }

  @Test
  void 차수_목록이_섞인_순서로_들어와도_차수_문자열_순으로_묶는다() {
    // Given
    List<BidOrdRow> ords = List.of(active("010", T002), active("009", T001), active("000", T000));

    // When
    List<BidChangeStep> steps = assembler.assemble(List.of(), ords);

    // Then
    assertThat(steps).extracting(BidChangeStep::bidNoticeOrd).containsExactly("009", "010");
    assertThat(steps).extracting(BidChangeStep::prevBidOrd).containsExactly("000", "009");
  }

  @Test
  void 등록시각이_없는_차수의_묶음은_changedAt이_null이다() {
    // Given
    List<BidOrdRow> ords = List.of(active("000", T000), active("001", null));

    // When
    List<BidChangeStep> steps = assembler.assemble(List.of(), ords);

    // Then
    assertThat(steps).hasSize(1);
    assertThat(steps.get(0).bidNoticeOrd()).isEqualTo("001");
    assertThat(steps.get(0).changedAt()).isNull();
  }

  @Test
  void 취소공고_차수에_적힌_행은_버리고_다음_정정공고_묶음의_앞_차수는_계산값을_쓴다() {
    // Given
    List<BidOrdRow> ords =
        List.of(active("000", T000), ord("001", BidStatus.CANCELED, T001), active("002", T002));
    List<BidChangeRow> rows =
        List.of(
            row("001", "000", BidChangeType.TITLE, "가", "나", T001),
            row(
                "002",
                "001",
                BidChangeType.CLOSE_AT,
                "2026-11-01T10:00",
                "2026-11-05T10:00",
                T002));

    // When
    List<BidChangeStep> steps = assembler.assemble(rows, ords);

    // Then
    assertThat(steps).hasSize(1);
    assertThat(steps.get(0).bidNoticeOrd()).isEqualTo("002");
    assertThat(steps.get(0).prevBidOrd()).isEqualTo("000");
    assertThat(steps.get(0).changes())
        .containsExactly(change(BidChangeType.CLOSE_AT, "2026-11-01T10:00", "2026-11-05T10:00"));
  }
}
