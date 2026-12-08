package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidLimits;
import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidSummaryInput;
import com.ssafy.bidalarm.bid.domain.BidSummaryInputStatus;
import com.ssafy.bidalarm.bid.domain.LicenseLimitRow;
import com.ssafy.bidalarm.bid.domain.LimitState;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

class BidSummaryInputBuilderTest {

  private static final LocalDateTime NOTICED = LocalDateTime.of(2026, 12, 1, 0, 0);
  private static final LocalDateTime CLOSE = LocalDateTime.of(2026, 12, 10, 18, 0);
  private static final LocalDateTime OPEN = LocalDateTime.of(2026, 12, 11, 11, 0);

  private final BidSummaryInputBuilder builder = new BidSummaryInputBuilder();

  private static BidNotice notice(
      Long estimated,
      Long budget,
      String award,
      String contract,
      LocalDateTime noticed,
      LocalDateTime close,
      LocalDateTime open) {
    BidNotice n = new BidNotice();
    ReflectionTestUtils.setField(n, "estimatedPrice", estimated);
    ReflectionTestUtils.setField(n, "budgetAmount", budget);
    ReflectionTestUtils.setField(n, "awardMethodName", award);
    ReflectionTestUtils.setField(n, "contractMethod", contract);
    ReflectionTestUtils.setField(n, "noticedAt", noticed);
    ReflectionTestUtils.setField(n, "closeAt", close);
    ReflectionTestUtils.setField(n, "openAt", open);
    return n;
  }

  private static BidNotice full() {
    return notice(120_000_000L, null, "적격심사제", "일반계약", NOTICED, CLOSE, OPEN);
  }

  private static BidLimits noLimits() {
    return new BidLimits(LimitState.NONE, List.of(), LimitState.NONE, List.of());
  }

  private static LicenseLimitRow row(int g, int n, String name) {
    return new LicenseLimitRow(g, n, "C" + g + n, name, null);
  }

  @Test
  void 정상_공고는_자격_금액_평가방식_일정을_글자로_만든다() {
    BidLimits limits =
        new BidLimits(
            LimitState.LIMITED,
            List.of("부산광역시", "경상남도"),
            LimitState.LIMITED,
            List.of(row(1, 1, "정보통신공사업"), row(1, 2, "전기공사업"), row(2, 1, "소프트웨어사업자")));

    BidSummaryInput r = builder.build(full(), limits);

    assertThat(r.status()).isEqualTo(BidSummaryInputStatus.READY);
    assertThat(r.qualification())
        .isEqualTo("지역 제한: 부산광역시·경상남도 / 면허 제한: [정보통신공사업 + 전기공사업] 또는 [소프트웨어사업자]");
    assertThat(r.amount()).isEqualTo("추정가격 120,000,000원");
    assertThat(r.amountText()).isEqualTo("120,000,000원");
    assertThat(r.evaluation()).isEqualTo("적격심사제");
    assertThat(r.schedule())
        .isEqualTo("공고 2026-12-01 00:00 / 마감 2026-12-10 18:00 / 개찰 2026-12-11 11:00");
    assertThat(r.closeText()).isEqualTo("2026-12-10 18:00");
  }

  @ParameterizedTest
  @ValueSource(longs = {0})
  @NullSource
  void 추정가격이_없거나_0이면_배정예산을_쓴다(Long estimated) {
    BidNotice n = notice(estimated, 3_000_000L, "적격심사제", null, NOTICED, CLOSE, OPEN);

    BidSummaryInput r = builder.build(n, noLimits());

    assertThat(r.amount()).isEqualTo("배정예산 3,000,000원");
    assertThat(r.amountText()).isEqualTo("3,000,000원");
  }

  @ParameterizedTest
  @ValueSource(longs = {0})
  @NullSource
  void 추정가격과_배정예산이_모두_없거나_0이면_금액은_null이다(Long budget) {
    BidNotice n = notice(null, budget, "적격심사제", null, NOTICED, CLOSE, OPEN);

    BidSummaryInput r = builder.build(n, noLimits());

    assertThat(r.status()).isEqualTo(BidSummaryInputStatus.READY);
    assertThat(r.amount()).isNull();
    assertThat(r.amountText()).isNull();
  }

  @ParameterizedTest
  @CsvSource({
    "5000000000,'추정가격 5,000,000,000원','5,000,000,000원'",
    "999,추정가격 999원,999원",
  })
  void 금액은_세자리마다_쉼표로_쓴다(long price, String amount, String amountText) {
    BidNotice n = notice(price, null, "적격심사제", null, NOTICED, CLOSE, OPEN);

    BidSummaryInput r = builder.build(n, noLimits());

    assertThat(r.amount()).isEqualTo(amount);
    assertThat(r.amountText()).isEqualTo(amountText);
  }

  @ParameterizedTest
  @CsvSource(
      value = {"NULL,일반계약,일반계약", "'   ',일반계약,일반계약", "NULL,NULL,NULL", "'  적격심사제 ',일반계약,적격심사제"},
      nullValues = "NULL")
  void 평가방식은_낙찰방법명_없으면_계약방법_둘다_없으면_null이다(String award, String contract, String expected) {
    BidNotice n = notice(1_000L, null, award, contract, NOTICED, CLOSE, OPEN);

    BidSummaryInput r = builder.build(n, noLimits());

    assertThat(r.evaluation()).isEqualTo(expected);
  }

  @Test
  void 마감이_없으면_마감_자리에_개찰일시를_쓴다() {
    BidNotice n = notice(1_000L, null, "적격심사제", null, NOTICED, null, OPEN);

    BidSummaryInput r = builder.build(n, noLimits());

    assertThat(r.schedule())
        .isEqualTo("공고 2026-12-01 00:00 / 마감 2026-12-11 11:00 / 개찰 2026-12-11 11:00");
    assertThat(r.closeText()).isEqualTo("2026-12-11 11:00");
  }

  @Test
  void 마감과_개찰이_모두_없으면_일정은_공고만_쓰고_closeText는_null이다() {
    BidNotice n = notice(1_000L, null, "적격심사제", null, NOTICED, null, null);

    BidSummaryInput r = builder.build(n, noLimits());

    assertThat(r.schedule()).isEqualTo("공고 2026-12-01 00:00");
    assertThat(r.closeText()).isNull();
  }

  @Test
  void 금액_평가방식_일정이_모두_없으면_생성_대상이_아니다() {
    BidNotice n = notice(null, null, null, null, null, null, null);

    BidSummaryInput r = builder.build(n, noLimits());

    assertThat(r.status()).isEqualTo(BidSummaryInputStatus.NOT_TARGET);
  }

  @Test
  void 지역_제한을_아직_안_받았으면_이번엔_안_만든다() {
    BidLimits limits =
        new BidLimits(LimitState.NOT_COLLECTED, List.of(), LimitState.NONE, List.of());

    BidSummaryInput r = builder.build(full(), limits);

    assertThat(r.status()).isEqualTo(BidSummaryInputStatus.NOT_YET);
  }

  @Test
  void 면허_제한을_아직_안_받았으면_이번엔_안_만든다() {
    BidLimits limits =
        new BidLimits(LimitState.NONE, List.of(), LimitState.NOT_COLLECTED, List.of());

    BidSummaryInput r = builder.build(full(), limits);

    assertThat(r.status()).isEqualTo(BidSummaryInputStatus.NOT_YET);
  }

  @Test
  void 지역과_면허가_모두_제한_없음이면_없음_글자를_쓴다() {
    BidSummaryInput r = builder.build(full(), noLimits());

    assertThat(r.qualification()).isEqualTo("지역 제한 없음 / 면허 제한 없음");
  }

  @Test
  void 면허_행이_순서_없이_와도_묶음_번호_순번_순으로_쓴다() {
    BidLimits limits =
        new BidLimits(
            LimitState.NONE,
            List.of(),
            LimitState.LIMITED,
            List.of(row(2, 1, "소프트웨어사업자"), row(1, 2, "전기공사업"), row(1, 1, "정보통신공사업")));

    BidSummaryInput r = builder.build(full(), limits);

    assertThat(r.qualification()).isEqualTo("지역 제한 없음 / 면허 제한: [정보통신공사업 + 전기공사업] 또는 [소프트웨어사업자]");
  }

  @Test
  void 같은_입력을_두_번_넣으면_결과가_같다() {
    BidLimits limits =
        new BidLimits(
            LimitState.LIMITED, List.of("부산광역시"), LimitState.LIMITED, List.of(row(1, 1, "전기공사업")));

    BidSummaryInput first = builder.build(full(), limits);
    BidSummaryInput second = builder.build(full(), limits);

    assertThat(first.status()).isEqualTo(BidSummaryInputStatus.READY);
    assertThat(second).isEqualTo(first);
  }
}
