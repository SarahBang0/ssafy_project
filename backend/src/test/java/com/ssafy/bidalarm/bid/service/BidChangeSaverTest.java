package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.bidalarm.bid.domain.BidChangeRow;
import com.ssafy.bidalarm.bid.domain.BidChangeType;
import com.ssafy.bidalarm.bid.mapper.BidChangeMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-DATA-06.2 bid_change 테이블과 저장. H2(MySQL 모드) 통합 테스트. 커밋하는 테스트라 @Transactional을 쓰지 않는다. */
@SpringBootTest
class BidChangeSaverTest {

  private static final String A = "R26BK01736987";
  private static final String B = "R26BK01774687";
  private static final LocalDateTime T = LocalDateTime.of(2026, 10, 16, 11, 26, 20);

  @Autowired BidChangeSaver saver;
  @Autowired BidChangeMapper mapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    clean();
    jdbc.update("INSERT INTO bid (bid_no) VALUES (?)", A);
    jdbc.update("INSERT INTO bid (bid_no) VALUES (?)", B);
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

  private static BidChangeRow row(
      String ord, String prev, BidChangeType type, String oldV, String newV, LocalDateTime at) {
    return new BidChangeRow(ord, prev, type, oldV, newV, at);
  }

  private static BidChangeRow simple(String ord, BidChangeType type, String oldV, String newV) {
    return row(ord, "000", type, oldV, newV, T);
  }

  private static final String ATT_HWPX =
      "공고서_국가_일반_국내_정보화전략계획_1468_SW대기업참여제한예외_공동이행_하도급계획적정성_차등(3점)_발표.hwpx";
  private static final String ATT_PDF =
      "공고서_국가_일반_국내_정보화전략계획_1468_SW대기업참여제한예외_공동이행_하도급계획적정성_차등(3점)_발표.pdf";
  private static final String ATT_ADDED =
      "정정공고서_국가_일반_국내_정보화전략계획_1468_SW대기업참여제한예외_공동이행_하도급계획적정성_차등(3점)_발표.pdf";

  /** BidChangeCalculatorTest의 국세청 샘플 6건 (000 → 001). */
  private static List<BidChangeRow> sixRows() {
    return List.of(
        row("001", "000", BidChangeType.CLOSE_AT, "2026-10-20T10:00:00", "2026-11-11T10:00:00", T),
        row("001", "000", BidChangeType.OPEN_AT, "2026-10-20T11:00:00", "2026-11-11T11:00:00", T),
        row("001", "000", BidChangeType.ATTACHMENT_REMOVED, ATT_HWPX, null, T),
        row("001", "000", BidChangeType.ATTACHMENT_REMOVED, ATT_PDF, null, T),
        row("001", "000", BidChangeType.ATTACHMENT_REMOVED, "긴급입찰 사유서.pdf", null, T),
        row("001", "000", BidChangeType.ATTACHMENT_ADDED, null, ATT_ADDED, T));
  }

  private List<Long> ids(String bidNo) {
    return jdbc.queryForList(
        "SELECT id FROM bid_change WHERE bid_no = ? ORDER BY id", Long.class, bidNo);
  }

  private int countAll() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM bid_change", Integer.class);
  }

  private void insertType(String type) {
    jdbc.update(
        "INSERT INTO bid_change (bid_no, bid_ord, prev_bid_ord, change_type)"
            + " VALUES (?, '001', '000', ?)",
        A,
        type);
  }

  // ---- 1. 테이블 ----

  @Test
  void 없는_종류를_직접_넣으면_DB가_막고_같은_INSERT의_정상_종류는_들어간다() {
    insertType("CLOSE_AT");
    assertThat(countAll()).isEqualTo(1);

    assertThatThrownBy(() -> insertType("XXX")).isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void 정해진_일곱_종류는_모두_저장된다() {
    for (BidChangeType type : BidChangeType.values()) {
      insertType(type.name());
    }

    assertThat(countAll()).isEqualTo(7);
  }

  // ---- 2. CASCADE ----

  @Test
  void 변경이_있는_공고를_bid에서_지우면_그_공고의_변경_행도_없어진다() {
    saver.save(A, sixRows());
    assertThat(ids(A)).hasSize(6);

    jdbc.update("DELETE FROM bid WHERE bid_no = ?", A);

    assertThat(countAll()).isZero();
  }

  // ---- 3. 샘플 6건 ----

  @Test
  void 국세청_샘플_변경_여섯건을_저장하고_꺼내면_값과_순서가_그대로다() {
    saver.save(A, sixRows());

    assertThat(mapper.findByBidNo(A)).containsExactlyElementsOf(sixRows());
  }

  // ---- 4. 꺼내는 순서 ----

  @Test
  void 차수_010_다음에_009를_저장해도_009_두줄이_저장한_순서로_먼저_나온다() {
    BidChangeRow ord010 = row("010", "009", BidChangeType.CLOSE_AT, "a", "b", T);
    BidChangeRow added = row("009", "008", BidChangeType.ATTACHMENT_ADDED, null, "x.pdf", T);
    BidChangeRow closeAt = row("009", "008", BidChangeType.CLOSE_AT, "c", "d", T);

    saver.save(A, List.of(ord010, added, closeAt));

    assertThat(mapper.findByBidNo(A)).containsExactly(added, closeAt, ord010);
  }

  // ---- 5. 다시 저장 ----

  @Test
  void 다른_목록을_다시_저장하면_새_목록만_남는다() {
    saver.save(A, sixRows());
    List<BidChangeRow> next = List.of(simple("002", BidChangeType.TITLE, "앞", "뒤"));

    saver.save(A, next);

    assertThat(mapper.findByBidNo(A)).containsExactlyElementsOf(next);
  }

  @Test
  void 빈_목록을_저장하면_그_공고의_행이_모두_없어진다() {
    saver.save(A, sixRows());

    saver.save(A, List.of());

    assertThat(mapper.findByBidNo(A)).isEmpty();
  }

  @Test
  void 행이_없는_공고에_빈_목록을_저장하면_그대로이고_예외가_없다() {
    assertThatCode(() -> saver.save(A, List.of())).doesNotThrowAnyException();

    assertThat(mapper.findByBidNo(A)).isEmpty();
  }

  // ---- 6. 같은 목록 ----

  @Test
  void 같은_목록을_다시_저장하면_행의_id가_그대로다() {
    saver.save(A, sixRows());
    List<Long> before = ids(A);

    saver.save(A, sixRows());

    assertThat(ids(A)).isEqualTo(before);
  }

  // ---- 7. 하나만 다른 목록 ----

  private static List<BidChangeRow> base() {
    return List.of(
        row("001", "000", BidChangeType.CLOSE_AT, "a", "b", T),
        row("001", "000", BidChangeType.OPEN_AT, "c", "d", T));
  }

  private static List<BidChangeRow> replaceFirst(BidChangeRow first) {
    return List.of(first, base().get(1));
  }

  static Stream<Arguments> oneDifference() {
    BidChangeRow f = base().get(0);
    BidChangeRow s = base().get(1);
    return Stream.of(
        Arguments.of(
            "뒤 차수",
            List.of(f, row("002", "000", s.type(), s.oldValue(), s.newValue(), s.changedAt()))),
        Arguments.of(
            "앞 차수",
            replaceFirst(row("001", "999", f.type(), f.oldValue(), f.newValue(), f.changedAt()))),
        Arguments.of(
            "종류",
            replaceFirst(
                row("001", "000", BidChangeType.TITLE, f.oldValue(), f.newValue(), f.changedAt()))),
        Arguments.of(
            "앞 값", replaceFirst(row("001", "000", f.type(), "달라짐", f.newValue(), f.changedAt()))),
        Arguments.of(
            "뒤 값", replaceFirst(row("001", "000", f.type(), f.oldValue(), "달라짐", f.changedAt()))),
        Arguments.of(
            "변경 시각",
            replaceFirst(
                row(
                    "001",
                    "000",
                    f.type(),
                    f.oldValue(),
                    f.newValue(),
                    LocalDateTime.of(2026, 10, 16, 11, 26, 21)))),
        Arguments.of("줄 순서", List.of(s, f)));
  }

  @ParameterizedTest(name = "{0}만 다르면 행이 새로 들어간다")
  @MethodSource("oneDifference")
  void 하나만_다른_목록을_저장하면_행이_새로_들어가_id가_바뀐다(String what, List<BidChangeRow> changed) {
    saver.save(A, base());
    List<Long> before = ids(A);

    saver.save(A, changed);

    assertThat(ids(A)).hasSize(2).doesNotContainAnyElementsOf(before);
    assertThat(mapper.findByBidNo(A)).containsExactlyElementsOf(changed);
  }

  // ---- 8. 다른 공고 ----

  @Test
  void 한_공고만_다시_저장하면_다른_공고의_행은_id까지_그대로다() {
    saver.save(A, sixRows());
    saver.save(B, base());
    List<Long> otherBefore = ids(B);

    saver.save(A, List.of());

    assertThat(ids(B)).isEqualTo(otherBefore);
    assertThat(mapper.findByBidNo(B)).containsExactlyElementsOf(base());
  }

  @Test
  void 없는_공고번호로_꺼내면_빈_목록이다() {
    saver.save(A, sixRows());

    assertThat(mapper.findByBidNo("R26BK00000000")).isEmpty();
  }

  // ---- 9. 길이 ----

  @Test
  void 오백자_값은_저장된다() {
    String value500 = "가".repeat(500);
    List<BidChangeRow> rows = List.of(simple("001", BidChangeType.TITLE, value500, value500));

    saver.save(A, rows);

    assertThat(mapper.findByBidNo(A)).containsExactlyElementsOf(rows);
  }

  @Test
  void 오백한자_값이_든_목록은_DB_예외가_나고_옛_행이_id까지_그대로다() {
    saver.save(A, sixRows());
    List<Long> before = ids(A);
    List<BidChangeRow> bad = new ArrayList<>();
    bad.add(simple("002", BidChangeType.TITLE, "앞", "뒤"));
    bad.add(simple("002", BidChangeType.TITLE, "가".repeat(501), "뒤"));

    assertThatThrownBy(() -> saver.save(A, bad)).isInstanceOf(DataAccessException.class);

    assertThat(ids(A)).isEqualTo(before);
    assertThat(mapper.findByBidNo(A)).containsExactlyElementsOf(sixRows());
  }
}
