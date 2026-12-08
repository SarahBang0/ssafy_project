package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.PreSpecRegistered;
import com.ssafy.bidalarm.bid.dto.PreSpecLead;
import java.time.LocalDateTime;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/** FR-DATA-10.1 「사전규격 ○일 먼저 공개」 계산 (순수 로직, KST 날짜 차이). */
class PreSpecLeadCalculatorTest {

  private static final String NO = "R26BD00271850";
  private static final String RAW = "{\"bfSpecRgstNo\":\"" + NO + "\",\"bidNtceNm\":\"사업\"}";

  private final PreSpecLeadCalculator calculator = new PreSpecLeadCalculator();

  private static Function<String, PreSpecRegistered> 등록(LocalDateTime registeredAt) {
    return no -> new PreSpecRegistered(no, registeredAt);
  }

  private static Function<String, PreSpecRegistered> 사전규격_없음() {
    return no -> null;
  }

  private PreSpecLead 계산(LocalDateTime registeredAt, LocalDateTime noticedAt) {
    return calculator.calculate(RAW, noticedAt, 등록(registeredAt));
  }

  @Test
  void 실측_공고는_사전규격_번호와_14일이_나온다() {
    PreSpecLead lead = 계산(LocalDateTime.of(2026, 9, 7, 10, 0), LocalDateTime.of(2026, 9, 21, 9, 0));

    assertThat(lead.preSpecNo()).isEqualTo(NO);
    assertThat(lead.leadDays()).isEqualTo(14);
  }

  @Test
  void 자정을_넘겨_등록_다음날_공고면_1일이다() {
    PreSpecLead lead = 계산(LocalDateTime.of(2026, 9, 6, 23, 59), LocalDateTime.of(2026, 9, 7, 0, 1));

    assertThat(lead.leadDays()).isEqualTo(1);
  }

  @Test
  void 같은_날_등록되고_공고되면_0일이다() {
    PreSpecLead lead = 계산(LocalDateTime.of(2026, 9, 7, 9, 0), LocalDateTime.of(2026, 9, 7, 18, 0));

    assertThat(lead.preSpecNo()).isEqualTo(NO);
    assertThat(lead.leadDays()).isZero();
  }

  @Test
  void 등록이_공고보다_늦으면_번호만_남고_일수는_null이다() {
    PreSpecLead lead = 계산(LocalDateTime.of(2026, 9, 22, 9, 0), LocalDateTime.of(2026, 9, 21, 9, 0));

    assertThat(lead.preSpecNo()).isEqualTo(NO);
    assertThat(lead.leadDays()).isNull();
  }

  @Test
  void 사전규격_등록일시가_null이면_번호만_남고_일수는_null이다() {
    PreSpecLead lead = 계산(null, LocalDateTime.of(2026, 9, 21, 9, 0));

    assertThat(lead.preSpecNo()).isEqualTo(NO);
    assertThat(lead.leadDays()).isNull();
  }

  @Test
  void 공고일시가_null이면_번호만_남고_일수는_null이다() {
    PreSpecLead lead = 계산(LocalDateTime.of(2026, 9, 7, 10, 0), null);

    assertThat(lead.preSpecNo()).isEqualTo(NO);
    assertThat(lead.leadDays()).isNull();
  }

  @Test
  void 최초_차수_행이_없으면_둘_다_null이다() {
    PreSpecLead lead = calculator.calculate(null, null, 등록(LocalDateTime.of(2026, 9, 7, 10, 0)));

    assertThat(lead.preSpecNo()).isNull();
    assertThat(lead.leadDays()).isNull();
  }

  @Test
  void 원문에_사전규격번호_키가_없으면_둘_다_null이다() {
    PreSpecLead lead =
        calculator.calculate(
            "{\"bidNtceNm\":\"사업\"}",
            LocalDateTime.of(2026, 9, 21, 9, 0),
            등록(LocalDateTime.of(2026, 9, 7, 10, 0)));

    assertThat(lead.preSpecNo()).isNull();
    assertThat(lead.leadDays()).isNull();
  }

  @Test
  void 원문의_사전규격번호가_빈_문자열이면_둘_다_null이다() {
    PreSpecLead lead =
        calculator.calculate(
            "{\"bfSpecRgstNo\":\"\"}",
            LocalDateTime.of(2026, 9, 21, 9, 0),
            등록(LocalDateTime.of(2026, 9, 7, 10, 0)));

    assertThat(lead.preSpecNo()).isNull();
    assertThat(lead.leadDays()).isNull();
  }

  @Test
  void pre_spec에_그_번호가_없으면_둘_다_null이다() {
    PreSpecLead lead = calculator.calculate(RAW, LocalDateTime.of(2026, 9, 21, 9, 0), 사전규격_없음());

    assertThat(lead.preSpecNo()).isNull();
    assertThat(lead.leadDays()).isNull();
  }
}
