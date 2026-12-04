package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.domain.BidChange;
import com.ssafy.bidalarm.bid.domain.BidChangeSource;
import com.ssafy.bidalarm.bid.domain.BidChangeType;
import com.ssafy.bidalarm.bid.domain.CleanedBidNotice;
import com.ssafy.bidalarm.global.client.G2bBidNotice;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** FR-DATA-06.1 두 차수 비교 (DB·스프링 없음). */
class BidChangeCalculatorTest {

  private static final Path SAMPLE_DIR = Path.of("..", "docs", "samples", "bid");
  private static final Path ONE_BID =
      SAMPLE_DIR.resolve("getBidPblancListInfoServc__R26BK01736987.json");
  private static final Path DAY_100 =
      SAMPLE_DIR.resolve("getBidPblancListInfoServc__20261016-day-100.json");
  private static final ObjectMapper MAPPER = new ObjectMapper();

  private static final LocalDateTime T_1020_10 = LocalDateTime.of(2026, 10, 20, 10, 0);
  private static final LocalDateTime T_1020_11 = LocalDateTime.of(2026, 10, 20, 11, 0);
  private static final LocalDateTime T_1111_10 = LocalDateTime.of(2026, 11, 11, 10, 0);
  private static final LocalDateTime T_1111_11 = LocalDateTime.of(2026, 11, 11, 11, 0);

  private final BidChangeCalculator calculator = new BidChangeCalculator();
  private final BidNoticeCleaner cleaner = new BidNoticeCleaner();

  // ---- 도우미 ----

  private static G2bBidNotice find(Path file, String bidNo, String ord) throws IOException {
    JsonNode items =
        MAPPER.readTree(Files.readString(file, StandardCharsets.UTF_8)).at("/response/body/items");
    for (JsonNode item : items) {
      if (bidNo.equals(item.path("bidNtceNo").asText())
          && ord.equals(item.path("bidNtceOrd").asText())) {
        Map<String, String> fields = new LinkedHashMap<>();
        item.fields()
            .forEachRemaining(
                e -> fields.put(e.getKey(), e.getValue().isNull() ? null : e.getValue().asText()));
        return new G2bBidNotice(fields, item.toString());
      }
    }
    throw new IllegalStateException(bidNo + " " + ord + " 샘플 없음");
  }

  /** 샘플 한 차수를 정제 값 + 원문 ntceSpecFileNm1~10 으로 만든다. */
  private BidChangeSource sample(Path file, String bidNo, String ord) throws IOException {
    G2bBidNotice raw = find(file, bidNo, ord);
    CleanedBidNotice c = cleaner.clean(raw);
    List<String> names = new ArrayList<>();
    for (int n = 1; n <= 10; n++) {
      String name = raw.fields().get("ntceSpecFileNm" + n);
      if (name != null) {
        names.add(name);
      }
    }
    return new BidChangeSource(
        c.closeAt(), c.openAt(), c.estimatedPrice(), c.budgetAmount(), c.title(), names);
  }

  private static BidChangeSource src(
      LocalDateTime closeAt,
      LocalDateTime openAt,
      Long estimated,
      Long budget,
      String title,
      List<String> names) {
    return new BidChangeSource(closeAt, openAt, estimated, budget, title, names);
  }

  /** 마감·개찰·금액·공고명·첨부가 모두 같은 기본 차수. */
  private static BidChangeSource base() {
    return src(T_1020_10, T_1020_11, 100L, 200L, "공고명", List.of("a.pdf"));
  }

  private static BidChangeSource withPrices(Long estimated, Long budget) {
    return src(T_1020_10, T_1020_11, estimated, budget, "공고명", List.of("a.pdf"));
  }

  private static BidChangeSource withTimes(LocalDateTime closeAt, LocalDateTime openAt) {
    return src(closeAt, openAt, 100L, 200L, "공고명", List.of("a.pdf"));
  }

  private static BidChangeSource withNames(List<String> names) {
    return src(T_1020_10, T_1020_11, 100L, 200L, "공고명", names);
  }

  private static BidChange change(BidChangeType type, String oldValue, String newValue) {
    return new BidChange(type, oldValue, newValue);
  }

  // ---- 1. 샘플 정상 ----

  @Test
  void 국세청_샘플_000에서_001로_바뀌면_마감_개찰_첨부_빠짐_더해짐_여섯건이_순서대로_나온다() throws IOException {
    BidChangeSource before = sample(ONE_BID, "R26BK01736987", "000");
    BidChangeSource after = sample(ONE_BID, "R26BK01736987", "001");

    List<BidChange> result = calculator.calculate(before, after);

    assertThat(result)
        .containsExactly(
            change(BidChangeType.CLOSE_AT, "2026-10-20T10:00:00", "2026-11-11T10:00:00"),
            change(BidChangeType.OPEN_AT, "2026-10-20T11:00:00", "2026-11-11T11:00:00"),
            change(
                BidChangeType.ATTACHMENT_REMOVED,
                "공고서_국가_일반_국내_정보화전략계획_1468_SW대기업참여제한예외_공동이행_하도급계획적정성_차등(3점)_발표.hwpx",
                null),
            change(
                BidChangeType.ATTACHMENT_REMOVED,
                "공고서_국가_일반_국내_정보화전략계획_1468_SW대기업참여제한예외_공동이행_하도급계획적정성_차등(3점)_발표.pdf",
                null),
            change(BidChangeType.ATTACHMENT_REMOVED, "긴급입찰 사유서.pdf", null),
            change(
                BidChangeType.ATTACHMENT_ADDED,
                null,
                "정정공고서_국가_일반_국내_정보화전략계획_1468_SW대기업참여제한예외_공동이행_하도급계획적정성_차등(3점)_발표.pdf"));
  }

  @ParameterizedTest(name = "{0} {1} → {2}")
  @MethodSource("noChangeSamples")
  void 샘플에서_비교_항목이_하나도_안_바뀐_변경공고는_빈_목록이다(String bidNo, String beforeOrd, String afterOrd)
      throws IOException {
    BidChangeSource before = sample(DAY_100, bidNo, beforeOrd);
    BidChangeSource after = sample(DAY_100, bidNo, afterOrd);

    List<BidChange> result = calculator.calculate(before, after);

    assertThat(result).isEmpty();
  }

  static Stream<Arguments> noChangeSamples() {
    return Stream.of(
        Arguments.of("R26BK01774641", "000", "001"),
        Arguments.of("R26BK01774687", "000", "001"),
        Arguments.of("R26BK01774687", "001", "002"));
  }

  // ---- 3. 금액 ----

  @ParameterizedTest(name = "추정 {0}→{1}, 배정 {2}→{3}")
  @MethodSource("priceChanges")
  void 금액이_다르면_다른_금액_항목만_쉼표없는_숫자로_나온다(
      long estBefore, long estAfter, long budBefore, long budAfter, List<BidChange> expected) {
    BidChangeSource before = withPrices(estBefore, budBefore);
    BidChangeSource after = withPrices(estAfter, budAfter);

    List<BidChange> result = calculator.calculate(before, after);

    assertThat(result).containsExactlyElementsOf(expected);
  }

  static Stream<Arguments> priceChanges() {
    BidChange est = change(BidChangeType.ESTIMATED_PRICE, "1401818182", "1500000000");
    BidChange bud = change(BidChangeType.BUDGET_AMOUNT, "1553562760", "1600000000");
    return Stream.of(
        Arguments.of(1401818182L, 1500000000L, 1553562760L, 1553562760L, List.of(est)),
        Arguments.of(1401818182L, 1401818182L, 1553562760L, 1600000000L, List.of(bud)),
        Arguments.of(1401818182L, 1500000000L, 1553562760L, 1600000000L, List.of(est, bud)));
  }

  // ---- 4. 없음 경계 ----

  @ParameterizedTest(name = "추정가격 {0} → {1}")
  @MethodSource("estimatedPriceBoundaries")
  void 추정가격이_없음과_값_사이에서_바뀌면_없는_쪽은_null인_변경이다(
      Long beforePrice, Long afterPrice, String oldValue, String newValue) {
    BidChangeSource before = withPrices(beforePrice, 200L);
    BidChangeSource after = withPrices(afterPrice, 200L);

    List<BidChange> result = calculator.calculate(before, after);

    assertThat(result).containsExactly(change(BidChangeType.ESTIMATED_PRICE, oldValue, newValue));
  }

  static Stream<Arguments> estimatedPriceBoundaries() {
    return Stream.of(
        Arguments.of(null, 50_000_000L, null, "50000000"),
        Arguments.of(50_000_000L, null, "50000000", null),
        Arguments.of(1L, 50_000_000L, "1", "50000000"));
  }

  @Test
  void 금액이_앞뒤_모두_없으면_변경이_아니다() {
    BidChangeSource before = withPrices(null, null);
    BidChangeSource after = withPrices(null, null);

    List<BidChange> result = calculator.calculate(before, after);

    assertThat(result).isEmpty();
  }

  @ParameterizedTest(name = "개찰일시 {0} → {1}")
  @MethodSource("openAtBoundaries")
  void 개찰일시가_없음과_값_사이에서_바뀌면_없는_쪽은_null인_변경이다(
      LocalDateTime beforeOpen, LocalDateTime afterOpen, String oldValue, String newValue) {
    BidChangeSource before = withTimes(T_1020_10, beforeOpen);
    BidChangeSource after = withTimes(T_1020_10, afterOpen);

    List<BidChange> result = calculator.calculate(before, after);

    assertThat(result).containsExactly(change(BidChangeType.OPEN_AT, oldValue, newValue));
  }

  static Stream<Arguments> openAtBoundaries() {
    return Stream.of(
        Arguments.of(null, T_1020_11, null, "2026-10-20T11:00:00"),
        Arguments.of(T_1020_11, null, "2026-10-20T11:00:00", null));
  }

  // ---- 5. 공고명 ----

  @Test
  void 공고명이_다르면_앞뒤_글자_그대로_한건이_나온다() {
    BidChangeSource before = src(T_1020_10, T_1020_11, 100L, 200L, "앞 공고명", List.of("a.pdf"));
    BidChangeSource after = src(T_1020_10, T_1020_11, 100L, 200L, "정정 공고명", List.of("a.pdf"));

    List<BidChange> result = calculator.calculate(before, after);

    assertThat(result).containsExactly(change(BidChangeType.TITLE, "앞 공고명", "정정 공고명"));
  }

  // ---- 6·7. 마감 = 개찰 ----

  @Test
  void 앞뒤_모두_마감과_개찰이_같으면_개찰_한건만_나온다() {
    BidChangeSource before = withTimes(T_1020_11, T_1020_11);
    BidChangeSource after = withTimes(T_1111_11, T_1111_11);

    List<BidChange> result = calculator.calculate(before, after);

    assertThat(result)
        .containsExactly(
            change(BidChangeType.OPEN_AT, "2026-10-20T11:00:00", "2026-11-11T11:00:00"));
  }

  @Test
  void 앞이_마감과_개찰_모두_없고_뒤가_둘_다_같으면_개찰_없음에서_값_한건만_나온다() {
    BidChangeSource before = withTimes(null, null);
    BidChangeSource after = withTimes(T_1111_11, T_1111_11);

    List<BidChange> result = calculator.calculate(before, after);

    assertThat(result).containsExactly(change(BidChangeType.OPEN_AT, null, "2026-11-11T11:00:00"));
  }

  @Test
  void 앞은_마감과_개찰이_다르고_뒤는_둘_다_11시이면_마감_한건만_나온다() {
    BidChangeSource before = withTimes(T_1020_10, T_1020_11);
    BidChangeSource after = withTimes(T_1020_11, T_1020_11);

    List<BidChange> result = calculator.calculate(before, after);

    assertThat(result)
        .containsExactly(
            change(BidChangeType.CLOSE_AT, "2026-10-20T10:00:00", "2026-10-20T11:00:00"));
  }

  @Test
  void 앞은_마감과_개찰이_둘_다_11시이고_뒤는_마감_10시_개찰_12시이면_마감과_개찰_두건이_나온다() {
    LocalDateTime t12 = LocalDateTime.of(2026, 10, 20, 12, 0);
    BidChangeSource before = withTimes(T_1020_11, T_1020_11);
    BidChangeSource after = withTimes(T_1020_10, t12);

    List<BidChange> result = calculator.calculate(before, after);

    assertThat(result)
        .containsExactly(
            change(BidChangeType.CLOSE_AT, "2026-10-20T11:00:00", "2026-10-20T10:00:00"),
            change(BidChangeType.OPEN_AT, "2026-10-20T11:00:00", "2026-10-20T12:00:00"));
  }

  // ---- 8. 첨부 이름 ----

  @Test
  void 첨부_이름의_앞뒤_공백만_다르면_변경이_아니다() {
    BidChangeSource before = withNames(List.of("a.pdf"));
    BidChangeSource after = withNames(List.of("  a.pdf "));

    List<BidChange> result = calculator.calculate(before, after);

    assertThat(result).isEmpty();
  }

  @Test
  void 첨부_이름_끝에_전각_공백만_더해지면_변경이_아니다() {
    BidChangeSource before = withNames(List.of("a.pdf"));
    BidChangeSource after = withNames(List.of("a.pdf　"));

    List<BidChange> result = calculator.calculate(before, after);

    assertThat(result).isEmpty();
  }

  @Test
  void 첨부는_이름순이_아니라_빠진_것은_앞_차수_더해진_것은_뒤_차수의_순서로_나온다() {
    BidChangeSource before = withNames(List.of("c.pdf", "b.pdf"));
    BidChangeSource after = withNames(List.of("z.pdf", "a.pdf"));

    List<BidChange> result = calculator.calculate(before, after);

    assertThat(result)
        .containsExactly(
            change(BidChangeType.ATTACHMENT_REMOVED, "c.pdf", null),
            change(BidChangeType.ATTACHMENT_REMOVED, "b.pdf", null),
            change(BidChangeType.ATTACHMENT_ADDED, null, "z.pdf"),
            change(BidChangeType.ATTACHMENT_ADDED, null, "a.pdf"));
  }

  @Test
  void 첨부_이름의_대소문자만_다르면_빠짐_하나와_더해짐_하나다() {
    BidChangeSource before = withNames(List.of("a.pdf"));
    BidChangeSource after = withNames(List.of("A.PDF"));

    List<BidChange> result = calculator.calculate(before, after);

    assertThat(result)
        .containsExactly(
            change(BidChangeType.ATTACHMENT_REMOVED, "a.pdf", null),
            change(BidChangeType.ATTACHMENT_ADDED, null, "A.PDF"));
  }

  @Test
  void 이름이_빈_첨부가_늘어나도_변경이_아니다() {
    BidChangeSource before = withNames(List.of("a.pdf"));
    BidChangeSource after = withNames(Arrays.asList("a.pdf", null, "", "   "));

    List<BidChange> result = calculator.calculate(before, after);

    assertThat(result).isEmpty();
  }

  @Test
  void 같은_이름이_두개에서_한개가_되어도_변경이_아니다() {
    BidChangeSource before = withNames(List.of("a.pdf", "a.pdf"));
    BidChangeSource after = withNames(List.of("a.pdf"));

    List<BidChange> result = calculator.calculate(before, after);

    assertThat(result).isEmpty();
  }

  // ---- 9. 순서 ----

  @Test
  void 모든_항목이_다르면_종류_순서대로_나온다() {
    BidChangeSource before = src(T_1020_10, T_1020_11, 100L, 200L, "앞 공고명", List.of("old.pdf"));
    BidChangeSource after = src(T_1111_10, T_1111_11, 300L, 400L, "뒤 공고명", List.of("new.pdf"));

    List<BidChange> result = calculator.calculate(before, after);

    assertThat(result)
        .extracting(BidChange::type)
        .containsExactly(
            BidChangeType.CLOSE_AT,
            BidChangeType.OPEN_AT,
            BidChangeType.ESTIMATED_PRICE,
            BidChangeType.BUDGET_AMOUNT,
            BidChangeType.TITLE,
            BidChangeType.ATTACHMENT_REMOVED,
            BidChangeType.ATTACHMENT_ADDED);
  }
}
