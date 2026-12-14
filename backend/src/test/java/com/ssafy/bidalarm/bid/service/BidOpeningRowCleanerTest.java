package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidOpeningRow;
import com.ssafy.bidalarm.global.client.G2bOpeningRow;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class BidOpeningRowCleanerTest {

  private final BidOpeningRowCleaner cleaner = new BidOpeningRowCleaner();

  private static G2bOpeningRow row(String rank, String name, String ord, String rebid) {
    return new G2bOpeningRow(rank, name, "1234567890", "100", "88.1", "정상", ord, rebid);
  }

  private static G2bOpeningRow rank(String rank) {
    return row(rank, "업체", "000", "000");
  }

  private static G2bOpeningRow withAmount(String amount) {
    return new G2bOpeningRow("1", "업체", "1234567890", amount, "88.1", "정상", "000", "000");
  }

  private static G2bOpeningRow withRate(String rate) {
    return new G2bOpeningRow("1", "업체", "1234567890", "100", rate, "정상", "000", "000");
  }

  private static G2bOpeningRow withBizno(String bizno) {
    return new G2bOpeningRow("1", "업체", bizno, "100", "88.1", "정상", "000", "000");
  }

  private static BidOpeningRow cleaned(Integer rank, String name) {
    return new BidOpeningRow(rank, name, "1234567890", 100L, new BigDecimal("88.1"), "정상");
  }

  @Test
  void 일반_공고_샘플_여섯_줄은_순위_1에서_5_뒤에_빈_순위_줄이_온다() {
    // Given: 일반 샘플 R26BK01743600의 6줄
    List<G2bOpeningRow> rows =
        List.of(
            new G2bOpeningRow(
                "1", "동우바이오(주)", "3058157751", "154100", "88.201", "정상", "000", "000"),
            new G2bOpeningRow("2", "(주)그린월드", "1258123131", "154347", "88.342", "정상", "000", "000"),
            new G2bOpeningRow(
                "3", "주식회사 삼미환경", "1268158308", "154500", "88.43", "정상", "000", "000"),
            new G2bOpeningRow(
                "4", "주식회사 케이비아이울트라", "1258147787", "154520", "88.441", "정상", "000", "000"),
            new G2bOpeningRow("5", "주식회사 청림", "3128132137", "156050", "89.317", "정상", "000", "000"),
            new G2bOpeningRow(
                "", "주식회사 그린웨이", "3018129326", "153530", "87.874", "낙찰하한선 미달", "000", "000"));

    // When
    List<BidOpeningRow> result = cleaner.clean(rows);

    // Then
    assertThat(result).extracting(BidOpeningRow::rank).containsExactly(1, 2, 3, 4, 5, null);
    assertThat(result.get(5).companyName()).isEqualTo("주식회사 그린웨이");
  }

  @Test
  void 순위는_숫자_크기로_정렬한다() {
    // Given
    List<G2bOpeningRow> rows = List.of(rank("10"), rank("2"), rank("1"));

    // When
    List<BidOpeningRow> result = cleaner.clean(rows);

    // Then
    assertThat(result).extracting(BidOpeningRow::rank).containsExactly(1, 2, 10);
  }

  @Test
  void 금액_정수_글자는_숫자로_바꾼다() {
    // When
    List<BidOpeningRow> result = cleaner.clean(List.of(withAmount("154100")));

    // Then
    assertThat(result.get(0).bidAmount()).isEqualTo(154100L);
  }

  @ParameterizedTest
  @ValueSource(strings = {"154100.0", "1.5E8", "-1", ""})
  void 금액이_정수_형식이_아니면_null이다(String amount) {
    // When
    List<BidOpeningRow> result = cleaner.clean(List.of(withAmount(amount)));

    // Then
    assertThat(result.get(0).bidAmount()).isNull();
  }

  @Test
  void 투찰률_글자는_값_그대로_숫자로_바꾼다() {
    // When
    List<BidOpeningRow> result = cleaner.clean(List.of(withRate("88.201")));

    // Then
    assertThat(result.get(0).bidRate()).isEqualByComparingTo(new BigDecimal("88.201"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "abc"})
  void 투찰률이_숫자가_아니면_null이다(String rate) {
    // When
    List<BidOpeningRow> result = cleaner.clean(List.of(withRate(rate)));

    // Then
    assertThat(result.get(0).bidRate()).isNull();
  }

  @Test
  void 순위_글자는_숫자로_바꾼다() {
    // When
    List<BidOpeningRow> result = cleaner.clean(List.of(rank("3")));

    // Then
    assertThat(result.get(0).rank()).isEqualTo(3);
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "0", "abc"})
  void 순위가_양의_정수가_아니면_null이다(String rank) {
    // When
    List<BidOpeningRow> result = cleaner.clean(List.of(rank(rank)));

    // Then
    assertThat(result.get(0).rank()).isNull();
  }

  @Test
  void 빈_비고는_null이다() {
    // Given
    G2bOpeningRow input =
        new G2bOpeningRow("1", "업체", "1234567890", "100", "88.1", "", "000", "000");

    // When
    List<BidOpeningRow> result = cleaner.clean(List.of(input));

    // Then
    assertThat(result.get(0).remark()).isNull();
  }

  @Test
  void 같은_순위와_빈_순위_줄은_조달청_순서를_유지한다() {
    // Given
    List<G2bOpeningRow> rows =
        List.of(
            row("2", "A", "000", "000"),
            row("", "C", "000", "000"),
            row("2", "B", "000", "000"),
            row("", "D", "000", "000"));

    // When
    List<BidOpeningRow> result = cleaner.clean(rows);

    // Then
    assertThat(result).extracting(BidOpeningRow::companyName).containsExactly("A", "B", "C", "D");
  }

  @Test
  void 차수가_섞이면_마지막_차수_줄만_남는다() {
    // Given
    List<G2bOpeningRow> rows =
        List.of(
            row("1", "옛1", "000", "000"),
            row("2", "옛2", "000", "000"),
            row("1", "새", "001", "000"));

    // When
    List<BidOpeningRow> result = cleaner.clean(rows);

    // Then
    assertThat(result).extracting(BidOpeningRow::companyName).containsExactly("새");
  }

  @Test
  void 같은_차수에서_재입찰이_섞이면_마지막_재입찰_줄만_남는다() {
    // Given
    List<G2bOpeningRow> rows = List.of(row("1", "옛", "001", "000"), row("1", "새", "001", "001"));

    // When
    List<BidOpeningRow> result = cleaner.clean(rows);

    // Then
    assertThat(result).extracting(BidOpeningRow::companyName).containsExactly("새");
  }

  @Test
  void 빈_차수_줄은_000으로_보아_001_줄과_섞이면_빠진다() {
    // Given
    List<G2bOpeningRow> rows =
        List.of(row("1", "빈", "", "000"), row("2", "널", null, "000"), row("1", "새", "001", "000"));

    // When
    List<BidOpeningRow> result = cleaner.clean(rows);

    // Then
    assertThat(result).extracting(BidOpeningRow::companyName).containsExactly("새");
  }

  @Test
  void 빈_차수_줄만_있으면_모두_남는다() {
    // Given
    List<G2bOpeningRow> rows = List.of(row("1", "가", "", "000"), row("2", "나", "", "000"));

    // When
    List<BidOpeningRow> result = cleaner.clean(rows);

    // Then
    assertThat(result).extracting(BidOpeningRow::companyName).containsExactly("가", "나");
  }

  @Test
  void 순위_1이_하나면_그_줄이_1순위다() {
    // Given
    List<BidOpeningRow> list = List.of(cleaned(1, "일"), cleaned(2, "이"));

    // When
    Optional<BidOpeningRow> result = cleaner.firstPlace(list);

    // Then
    assertThat(result).map(BidOpeningRow::companyName).contains("일");
  }

  @Test
  void 순위_1이_둘이면_정렬한_첫_줄이_1순위다() {
    // Given
    List<BidOpeningRow> list = List.of(cleaned(1, "먼저"), cleaned(1, "나중"));

    // When
    Optional<BidOpeningRow> result = cleaner.firstPlace(list);

    // Then
    assertThat(result).map(BidOpeningRow::companyName).contains("먼저");
  }

  @Test
  void 순위_1이_없으면_1순위도_없다() {
    // Given
    List<BidOpeningRow> list = List.of(cleaned(2, "이"), cleaned(null, "빈"));

    // When
    Optional<BidOpeningRow> result = cleaner.firstPlace(list);

    // Then
    assertThat(result).isEmpty();
  }

  @Test
  void 빈_목록은_빈_목록이고_1순위도_없다() {
    // When
    List<BidOpeningRow> result = cleaner.clean(List.of());

    // Then
    assertThat(result).isEmpty();
    assertThat(cleaner.firstPlace(result)).isEmpty();
  }

  @Test
  void 사업자번호의_하이픈은_지운다() {
    // When
    List<BidOpeningRow> result = cleaner.clean(List.of(withBizno("123-45-67890")));

    // Then
    assertThat(result.get(0).businessNo()).isEqualTo("1234567890");
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"12345"})
  void 사업자번호가_열_자리가_아니면_null이다(String bizno) {
    // When
    List<BidOpeningRow> result = cleaner.clean(List.of(withBizno(bizno)));

    // Then
    assertThat(result.get(0).businessNo()).isNull();
  }
}
