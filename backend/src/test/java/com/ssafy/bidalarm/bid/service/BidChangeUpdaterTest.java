package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.domain.BidChangeRow;
import com.ssafy.bidalarm.bid.domain.BidChangeType;
import com.ssafy.bidalarm.bid.domain.CleanedBidNotice;
import com.ssafy.bidalarm.bid.mapper.BidChangeMapper;
import com.ssafy.bidalarm.global.client.G2bBidNotice;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-DATA-06.3 공고 하나 계산. H2(MySQL 모드) 통합 테스트. 커밋하는 테스트라 @Transactional을 쓰지 않는다. */
@SpringBootTest
class BidChangeUpdaterTest {

  private static final Path SAMPLE_DIR = Path.of("..", "docs", "samples", "bid");
  private static final Path ONE_BID =
      SAMPLE_DIR.resolve("getBidPblancListInfoServc__R26BK01736987.json");
  private static final Path DAY_100 =
      SAMPLE_DIR.resolve("getBidPblancListInfoServc__20261016-day-100.json");
  private static final ObjectMapper MAPPER = new ObjectMapper();

  private static final String NTS = "R26BK01736987";
  private static final String X = "R26BK01774687";
  private static final String Y = "R26BK01774641";
  private static final String Z = "R26BK01774291";
  private static final String BID = "R26BK09999999";

  private static final LocalDateTime OPEN = LocalDateTime.of(2026, 12, 1, 12, 0);
  private static final LocalDateTime REG_0 = LocalDateTime.of(2026, 10, 16, 9, 0);
  private static final LocalDateTime REG_1 = LocalDateTime.of(2026, 10, 16, 10, 0);
  private static final LocalDateTime REG_2 = LocalDateTime.of(2026, 10, 16, 11, 0);

  @Autowired BidChangeUpdater updater;
  @Autowired BidChangeMapper mapper;
  @Autowired BidNoticeSaver noticeSaver;
  @Autowired DataSource dataSource;

  final BidNoticeCleaner cleaner = new BidNoticeCleaner();
  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    clean();
  }

  /** 커밋하므로 다른 테스트 클래스에 행을 남기지 않는다. 변경 행은 bid 삭제 때 CASCADE로 없어진다. */
  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
  }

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

  /** 샘플 차수들을 정제해 BidNoticeSaver로 저장한다 (원문 raw_json 포함). */
  private void saveSamples(Path file, String bidNo, String... ords) throws IOException {
    for (String ord : ords) {
      noticeSaver.save(List.of(cleaner.clean(find(file, bidNo, ord))));
    }
  }

  /** 마감·제목만 바꿔 가며 쓰는 차수. 개찰·금액·원문은 같다. */
  private void saveNotice(
      String bidNo, String ord, String title, LocalDateTime closeAt, LocalDateTime registeredAt) {
    CleanedBidNotice notice =
        new CleanedBidNotice(
            bidNo,
            ord,
            null,
            null,
            null,
            title,
            null,
            null,
            null,
            null,
            100L,
            200L,
            null,
            closeAt,
            OPEN,
            registeredAt,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            "{}");
    noticeSaver.save(List.of(notice));
  }

  private static LocalDateTime close(int day) {
    return LocalDateTime.of(2026, 11, day, 10, 0);
  }

  private void cancel(String bidNo, String ord) {
    jdbc.update(
        "UPDATE bid_notice SET status = 'CANCELED' WHERE bid_no = ? AND bid_ord = ?", bidNo, ord);
  }

  private List<Long> ids(String bidNo) {
    return jdbc.queryForList(
        "SELECT id FROM bid_change WHERE bid_no = ? ORDER BY id", Long.class, bidNo);
  }

  private static BidChangeRow row(
      String ord, String prev, BidChangeType type, String oldV, String newV, LocalDateTime at) {
    return new BidChangeRow(ord, prev, type, oldV, newV, at);
  }

  private static final LocalDateTime T = LocalDateTime.of(2026, 10, 16, 11, 26, 20);
  private static final String ATT_HWPX =
      "공고서_국가_일반_국내_정보화전략계획_1468_SW대기업참여제한예외_공동이행_하도급계획적정성_차등(3점)_발표.hwpx";
  private static final String ATT_PDF =
      "공고서_국가_일반_국내_정보화전략계획_1468_SW대기업참여제한예외_공동이행_하도급계획적정성_차등(3점)_발표.pdf";
  private static final String ATT_ADDED =
      "정정공고서_국가_일반_국내_정보화전략계획_1468_SW대기업참여제한예외_공동이행_하도급계획적정성_차등(3점)_발표.pdf";

  /** BidChangeCalculatorTest·BidChangeSaverTest의 국세청 샘플 6건 (000 → 001). */
  private static List<BidChangeRow> sixRows() {
    return List.of(
        row("001", "000", BidChangeType.CLOSE_AT, "2026-10-20T10:00:00", "2026-11-11T10:00:00", T),
        row("001", "000", BidChangeType.OPEN_AT, "2026-10-20T11:00:00", "2026-11-11T11:00:00", T),
        row("001", "000", BidChangeType.ATTACHMENT_REMOVED, ATT_HWPX, null, T),
        row("001", "000", BidChangeType.ATTACHMENT_REMOVED, ATT_PDF, null, T),
        row("001", "000", BidChangeType.ATTACHMENT_REMOVED, "긴급입찰 사유서.pdf", null, T),
        row("001", "000", BidChangeType.ATTACHMENT_ADDED, null, ATT_ADDED, T));
  }

  // ---- 1~2. 샘플 ----

  @Test
  void 국세청_샘플_000과_001을_계산하면_변경_여섯건이_저장된다() throws IOException {
    saveSamples(ONE_BID, NTS, "000", "001");

    updater.update(NTS);

    assertThat(mapper.findByBidNo(NTS)).containsExactlyElementsOf(sixRows());
  }

  @Test
  void 비교_항목이_그대로인_샘플_공고_두개를_계산하면_행이_없다() throws IOException {
    saveSamples(DAY_100, Y, "000", "001");
    saveSamples(DAY_100, X, "000", "001", "002");

    updater.update(Y);
    updater.update(X);

    assertThat(mapper.findByBidNo(Y)).isEmpty();
    assertThat(mapper.findByBidNo(X)).isEmpty();
  }

  // ---- 3. 세 차수가 모두 다름 ----

  @Test
  void 세_차수가_모두_다르면_001은_000과_002는_001과_비교하고_변경_시각은_뒤_차수의_등록_시각이다() {
    saveNotice(BID, "000", "공고A", close(10), REG_0);
    saveNotice(BID, "001", "공고B", close(11), REG_1);
    saveNotice(BID, "002", "공고C", close(12), REG_2);

    updater.update(BID);

    assertThat(mapper.findByBidNo(BID))
        .extracting(
            BidChangeRow::bidOrd,
            BidChangeRow::prevBidOrd,
            BidChangeRow::type,
            BidChangeRow::changedAt)
        .containsExactly(
            org.assertj.core.api.Assertions.tuple("001", "000", BidChangeType.CLOSE_AT, REG_1),
            org.assertj.core.api.Assertions.tuple("001", "000", BidChangeType.TITLE, REG_1),
            org.assertj.core.api.Assertions.tuple("002", "001", BidChangeType.CLOSE_AT, REG_2),
            org.assertj.core.api.Assertions.tuple("002", "001", BidChangeType.TITLE, REG_2));

    // 차수 순서대로 넘기지 않으면 내용이 같아도 지우고 다시 넣어 id가 바뀐다
    List<Long> before = ids(BID);
    updater.update(BID);
    assertThat(ids(BID)).isEqualTo(before);
  }

  // ---- 11. 금액 칸 ----

  @Test
  void 추정가격과_배정예산을_바꿔_읽지_않는다() {
    saveNotice(BID, "000", "공고", close(10), REG_0);
    saveNotice(BID, "001", "공고", close(10), REG_1);
    jdbc.update("UPDATE bid_notice SET estimated_price = 300 WHERE bid_ord = '001'");

    updater.update(BID);

    assertThat(mapper.findByBidNo(BID))
        .containsExactly(row("001", "000", BidChangeType.ESTIMATED_PRICE, "100", "300", REG_1));
  }

  // ---- 4. 차수가 비어 있거나 하나 ----

  @Test
  void 차수_000과_002만_있으면_002를_000과_비교한다() {
    saveNotice(BID, "000", "공고A", close(10), REG_0);
    saveNotice(BID, "002", "공고C", close(12), REG_2);

    updater.update(BID);

    assertThat(mapper.findByBidNo(BID))
        .extracting(BidChangeRow::bidOrd, BidChangeRow::prevBidOrd)
        .containsOnly(org.assertj.core.api.Assertions.tuple("002", "000"))
        .hasSize(2);
  }

  @Test
  void 차수가_000만_있으면_행도_예외도_없다() {
    saveNotice(BID, "000", "공고A", close(10), REG_0);

    assertThatCode(() -> updater.update(BID)).doesNotThrowAnyException();

    assertThat(mapper.findByBidNo(BID)).isEmpty();
  }

  @Test
  void 차수가_001만_있으면_행도_예외도_없다() throws IOException {
    saveSamples(DAY_100, Z, "001");

    assertThatCode(() -> updater.update(Z)).doesNotThrowAnyException();

    assertThat(mapper.findByBidNo(Z)).isEmpty();
  }

  @Test
  void 공고가_없으면_행도_예외도_없다() {
    assertThatCode(() -> updater.update("R26BK00000000")).doesNotThrowAnyException();

    assertThat(mapper.findByBidNo("R26BK00000000")).isEmpty();
  }

  // ---- 5. 취소 차수 ----

  @Test
  void 취소된_001이_끼어_있으면_002를_000과_비교한_행만_남는다() {
    saveNotice(BID, "000", "공고A", close(10), REG_0);
    saveNotice(BID, "001", "취소 공고", close(11), REG_1);
    saveNotice(BID, "002", "공고C", close(10), REG_2);
    cancel(BID, "001");

    updater.update(BID);

    assertThat(mapper.findByBidNo(BID))
        .containsExactly(row("002", "000", BidChangeType.TITLE, "공고A", "공고C", REG_2));
  }

  @Test
  void 취소된_001만_뒤에_있으면_행이_없다() {
    saveNotice(BID, "000", "공고A", close(10), REG_0);
    saveNotice(BID, "001", "취소 공고", close(11), REG_1);
    cancel(BID, "001");

    updater.update(BID);

    assertThat(mapper.findByBidNo(BID)).isEmpty();
  }

  // ---- 6. 다시 계산 ----

  @Test
  void 같은_공고를_두_번_계산해도_행의_id가_그대로다() throws IOException {
    saveSamples(ONE_BID, NTS, "000", "001");
    updater.update(NTS);
    List<Long> before = ids(NTS);

    updater.update(NTS);

    assertThat(before).hasSize(6);
    assertThat(ids(NTS)).isEqualTo(before);
  }

  @Test
  void 차수_000과_002를_계산한_뒤_001이_늦게_들어와_다시_계산하면_001은_000과_002는_001과_비교한다() {
    saveNotice(BID, "000", "공고A", close(10), REG_0);
    saveNotice(BID, "002", "공고C", close(10), REG_2);
    updater.update(BID);

    saveNotice(BID, "001", "공고B", close(10), REG_1);
    updater.update(BID);

    assertThat(mapper.findByBidNo(BID))
        .containsExactly(
            row("001", "000", BidChangeType.TITLE, "공고A", "공고B", REG_1),
            row("002", "001", BidChangeType.TITLE, "공고B", "공고C", REG_2));
  }

  // ---- 7. 값이 바뀐 뒤 다시 계산 ----

  @Test
  void 차수_001의_마감이_바뀌어_다시_저장된_뒤_계산하면_뒤_값이_바뀐_마감이다() {
    saveNotice(BID, "000", "공고", close(10), REG_0);
    saveNotice(BID, "001", "공고", close(11), REG_1);
    updater.update(BID);

    saveNotice(BID, "001", "공고", close(18), REG_1);
    updater.update(BID);

    assertThat(mapper.findByBidNo(BID))
        .containsExactly(
            row(
                "001",
                "000",
                BidChangeType.CLOSE_AT,
                "2026-11-10T10:00:00",
                "2026-11-18T10:00:00",
                REG_1));
  }

  @Test
  void 차수_001이_다시_저장되어_000과_같은_값이_되면_그_행이_없어진다() {
    saveNotice(BID, "000", "공고", close(10), REG_0);
    saveNotice(BID, "001", "공고", close(11), REG_1);
    updater.update(BID);
    assertThat(mapper.findByBidNo(BID)).hasSize(1);

    saveNotice(BID, "001", "공고", close(10), REG_1);
    updater.update(BID);

    assertThat(mapper.findByBidNo(BID)).isEmpty();
  }

  // ---- 8. 원문을 읽지 못함 ----

  @Test
  void 원문이_JSON_객체가_아니면_예외가_나고_그_공고의_옛_행은_id까지_그대로다() throws IOException {
    saveSamples(ONE_BID, NTS, "000", "001");
    updater.update(NTS);
    List<Long> before = ids(NTS);
    jdbc.update(
        "UPDATE bid_notice SET raw_json = '\"문자열\"' FORMAT JSON WHERE bid_no = ? AND bid_ord = '001'",
        NTS);

    assertThatThrownBy(() -> updater.update(NTS)).isInstanceOf(IllegalStateException.class);

    assertThat(ids(NTS)).isEqualTo(before);
    assertThat(mapper.findByBidNo(NTS)).containsExactlyElementsOf(sixRows());
  }
}
