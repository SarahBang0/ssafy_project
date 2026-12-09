package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidChange;
import com.ssafy.bidalarm.bid.domain.BidChangeNoteInput;
import com.ssafy.bidalarm.bid.domain.BidChangeStep;
import com.ssafy.bidalarm.bid.domain.BidChangeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BidChangeNoteInputBuilderTest {

  private final BidChangeNoteInputBuilder builder = new BidChangeNoteInputBuilder();

  private static BidChangeStep step(BidChange... changes) {
    return new BidChangeStep("001", "000", LocalDateTime.of(2026, 10, 1, 9, 0), List.of(changes));
  }

  private static BidChange change(BidChangeType type, String oldValue, String newValue) {
    return new BidChange(type, oldValue, newValue);
  }

  private BidChangeNoteInput input(BidChange... changes) {
    Optional<BidChangeNoteInput> result = builder.build(step(changes));
    assertThat(result).isPresent();
    return result.get();
  }

  private String joinedFacts(BidChange... changes) {
    return String.join("\n", input(changes).facts());
  }

  @Test
  void 달라진_항목이_없으면_해설_대상이_아니다() {
    assertThat(builder.build(step())).isEmpty();
  }

  @Test
  void 마감이_5일_늦어지면_일수와_새_시각이_사실에_들어간다() {
    String facts =
        joinedFacts(change(BidChangeType.CLOSE_AT, "2026-10-20T10:00:00", "2026-10-25T09:00:00"));

    assertThat(facts).contains("마감이 5일 늦어짐").contains("2026-10-25 09:00");
  }

  @Test
  void 마감이_자정을_넘겨_두_시간_늦어지면_달력_날짜_차이인_1일로_센다() {
    String facts =
        joinedFacts(change(BidChangeType.CLOSE_AT, "2026-10-20T23:00:00", "2026-10-21T01:00:00"));

    assertThat(facts).contains("1일 늦어짐");
  }

  @Test
  void 마감이_5일_당겨지면_앞당겨짐으로_쓴다() {
    String facts =
        joinedFacts(change(BidChangeType.CLOSE_AT, "2026-10-25T10:00:00", "2026-10-20T10:00:00"));

    assertThat(facts).contains("5일 앞당겨짐");
  }

  @Test
  void 같은_날_마감_시각만_바뀌면_시각_변경으로_쓴다() {
    String facts =
        joinedFacts(change(BidChangeType.CLOSE_AT, "2026-10-20T10:00:00", "2026-10-20T14:00:00"));

    assertThat(facts).contains("마감 시각이 바뀜 10:00 → 14:00");
  }

  @Test
  void 같은_날_분까지_같고_초만_다르면_초까지_쓴다() {
    String facts =
        joinedFacts(change(BidChangeType.CLOSE_AT, "2026-10-20T10:00:00", "2026-10-20T10:00:30"));

    assertThat(facts).contains("10:00:00 → 10:00:30");
  }

  @Test
  void 개찰이_5일_늦어지면_앞말이_개찰이다() {
    String facts =
        joinedFacts(change(BidChangeType.OPEN_AT, "2026-10-20T10:00:00", "2026-10-25T10:00:00"));

    assertThat(facts).contains("개찰이 5일 늦어짐");
  }

  @Test
  void 마감이_앞_값이_없다가_생기면_새로_정해짐으로_쓴다() {
    String facts = joinedFacts(change(BidChangeType.CLOSE_AT, null, "2026-10-25T09:00:00"));

    assertThat(facts).contains("새로 정해짐").doesNotContain("일 늦어짐").doesNotContain("일 앞당겨짐");
  }

  @Test
  void 마감이_뒤_값이_없어지면_없어짐으로_쓴다() {
    String facts = joinedFacts(change(BidChangeType.CLOSE_AT, "2026-10-20T10:00:00", null));

    assertThat(facts).contains("없어짐").doesNotContain("일 늦어짐").doesNotContain("일 앞당겨짐");
  }

  @Test
  void 추정가격과_배정예산이_10퍼센트_늘면_증감액과_퍼센트를_쓴다() {
    String facts =
        joinedFacts(
            change(BidChangeType.ESTIMATED_PRICE, "1000000000", "1100000000"),
            change(BidChangeType.BUDGET_AMOUNT, "1000000000", "1100000000"));

    assertThat(facts).contains("추정가격 100,000,000원(10%) 늘어남").contains("배정예산 100,000,000원(10%) 늘어남");
  }

  @Test
  void 증감이_0퍼센트로_반올림되면_퍼센트_괄호를_뺀다() {
    String facts = joinedFacts(change(BidChangeType.ESTIMATED_PRICE, "1000", "1004"));

    assertThat(facts).contains("4원 늘어남").doesNotContain("%");
  }

  @ParameterizedTest
  @CsvSource({"1000,1005,5원(1%) 늘어남", "1000,995,5원(1%) 줄어듦"})
  void 퍼센트는_정수로_반올림한다(String oldValue, String newValue, String expected) {
    String facts = joinedFacts(change(BidChangeType.ESTIMATED_PRICE, oldValue, newValue));

    assertThat(facts).contains(expected);
  }

  @Test
  void 앞_금액이_null이면_새로_기재됨으로_쓴다() {
    String facts = joinedFacts(change(BidChangeType.ESTIMATED_PRICE, null, "500"));

    assertThat(facts).contains("추정가격이 새로 기재됨: 500원");
  }

  @Test
  void 앞_금액이_0이면_퍼센트를_못_구하니_새로_기재됨으로_쓴다() {
    String facts = joinedFacts(change(BidChangeType.ESTIMATED_PRICE, "0", "500"));

    assertThat(facts).contains("추정가격이 새로 기재됨: 500원");
  }

  @Test
  void 앞이_null이고_뒤가_0이어도_새로_기재됨으로_쓴다() {
    String facts = joinedFacts(change(BidChangeType.ESTIMATED_PRICE, null, "0"));

    assertThat(facts).contains("추정가격이 새로 기재됨: 0원");
  }

  @Test
  void 뒤_금액이_null이면_기재가_없어짐으로_쓴다() {
    String facts = joinedFacts(change(BidChangeType.ESTIMATED_PRICE, "500", null));

    assertThat(facts).contains("추정가격 기재가 없어짐 (전: 500원)");
  }

  @Test
  void 앞_금액이_0이어도_뒤가_null이면_기재가_없어짐으로_쓴다() {
    String facts = joinedFacts(change(BidChangeType.ESTIMATED_PRICE, "0", null));

    assertThat(facts).contains("추정가격 기재가 없어짐 (전: 0원)");
  }

  @Test
  void 공고명이_바뀌면_바뀜_한_줄만_쓰고_제목_글자는_넣지_않는다() {
    String oldTitle = "서울시 도서관 정보화 사업 입찰 공고 (구)";
    String newTitle = "부산시 체육관 통합관제 구축 입찰 공고 (신)";

    BidChangeNoteInput result = input(change(BidChangeType.TITLE, oldTitle, newTitle));

    assertThat(result.facts()).anyMatch(f -> f.contains("공고명이 바뀜"));
    String facts = String.join("\n", result.facts());
    assertThat(facts).doesNotContain(oldTitle).doesNotContain(newTitle);
  }

  @Test
  void 첨부가_빠지고_추가되면_한_줄로_모으고_추가_파일_이름을_입력_순서로_준다() {
    BidChangeNoteInput result =
        input(
            change(BidChangeType.ATTACHMENT_REMOVED, "옛.hwp", null),
            change(BidChangeType.ATTACHMENT_ADDED, null, "나중.pdf"),
            change(BidChangeType.ATTACHMENT_ADDED, null, "가장먼저.hwp"));

    assertThat(result.facts()).filteredOn(f -> f.contains("첨부")).hasSize(1);
    assertThat(String.join("\n", result.facts())).contains("첨부 1개 빠지고 2개 추가됨");
    assertThat(result.addedFiles()).containsExactly("나중.pdf", "가장먼저.hwp");
  }

  @Test
  void 첨부가_추가만_되면_빠짐_부분을_빼고_쓴다() {
    BidChangeNoteInput result =
        input(
            change(BidChangeType.ATTACHMENT_ADDED, null, "a.pdf"),
            change(BidChangeType.ATTACHMENT_ADDED, null, "b.pdf"));

    assertThat(String.join("\n", result.facts())).contains("첨부 2개 추가됨");
  }

  @Test
  void 첨부가_빠지기만_하면_추가_부분을_빼고_추가_파일은_빈_목록이다() {
    BidChangeNoteInput result = input(change(BidChangeType.ATTACHMENT_REMOVED, "옛.hwp", null));

    assertThat(String.join("\n", result.facts())).contains("첨부 1개 빠짐");
    assertThat(result.addedFiles()).isEmpty();
  }

  @Test
  void 입력_순서가_섞여도_사실은_종류_선언_순서이고_같은_입력은_같은_출력이다() {
    BidChangeStep mixed =
        step(
            change(BidChangeType.ATTACHMENT_ADDED, null, "a.pdf"),
            change(BidChangeType.ESTIMATED_PRICE, "1000000000", "1100000000"),
            change(BidChangeType.CLOSE_AT, "2026-10-20T10:00:00", "2026-10-25T09:00:00"));

    BidChangeNoteInput first = builder.build(mixed).orElseThrow();
    BidChangeNoteInput second = builder.build(mixed).orElseThrow();

    assertThat(first.facts()).hasSize(3);
    assertThat(first.facts().get(0)).contains("마감");
    assertThat(first.facts().get(1)).contains("추정가격");
    assertThat(first.facts().get(2)).contains("첨부");
    assertThat(first).isEqualTo(second);
  }
}
