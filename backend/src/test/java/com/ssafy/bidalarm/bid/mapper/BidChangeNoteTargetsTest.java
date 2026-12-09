package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidChangeNoteTarget;
import java.time.LocalDateTime;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-AI-06.4 케이스 1~3. 변경 해설 후보 읽기. 고정 시각 2026-12-10 12:00 (KST). */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BidChangeNoteTargetsTest {

  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 12, 0);
  private static final String PREFIX = "RT64";

  @Autowired BidChangeNoteMapper mapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
  }

  private void notice(
      String bidNo,
      String ord,
      String status,
      LocalDateTime registeredAt,
      LocalDateTime closeAt,
      LocalDateTime openAt) {
    jdbc.update(
        "INSERT INTO bid (bid_no) SELECT ? WHERE NOT EXISTS (SELECT 1 FROM bid WHERE bid_no = ?)",
        bidNo,
        bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, registered_at, close_at, open_at,"
            + " raw_json, collected_at) VALUES (?, ?, ?, '제목', ?, ?, ?, '{}',"
            + " '2026-12-09 09:00:00')",
        bidNo,
        ord,
        status,
        registeredAt,
        closeAt,
        openAt);
  }

  private void change(String bidNo, String ord, String prevOrd) {
    jdbc.update(
        "INSERT INTO bid_change (bid_no, bid_ord, prev_bid_ord, change_type, old_value, new_value,"
            + " changed_at) VALUES (?, ?, ?, 'TITLE', '앞', '뒤', '2026-12-09 09:00:00')",
        bidNo,
        ord,
        prevOrd);
  }

  private void note(String bidNo, String ord) {
    jdbc.update(
        "INSERT INTO bid_change_note (bid_no, bid_ord, note_text, made_at) VALUES (?, ?, '해설',"
            + " '2026-12-10 09:00:00')",
        bidNo,
        ord);
  }

  /** 000 + 변경 행이 있는 001. 마감·개찰은 최신 차수(001)에 둔다. */
  private void changedBid(String bidNo, LocalDateTime closeAt, LocalDateTime openAt) {
    LocalDateTime reg = LocalDateTime.of(2026, 12, 9, 9, 0);
    notice(bidNo, "000", "ACTIVE", reg, NOW.plusDays(5), null);
    notice(bidNo, "001", "ACTIVE", reg, closeAt, openAt);
    change(bidNo, "001", "000");
  }

  private List<String> targetKeys() {
    return mapper.findTargets(NOW, 50, 0).stream()
        .filter(t -> t.bidNo().startsWith(PREFIX))
        .map(t -> t.bidNo() + "-" + t.bidOrd())
        .toList();
  }

  private List<String> targetBidNos() {
    return mapper.findTargets(NOW, 50, 0).stream()
        .map(BidChangeNoteTarget::bidNo)
        .filter(no -> no.startsWith(PREFIX))
        .toList();
  }

  // 1
  @ParameterizedTest(name = "{0} -> 후보 {1}")
  @CsvSource({
    "RT64A1, false",
    "RT64A2, true",
    "RT64A3, true",
    "RT64A4, false",
    "RT64A5, false",
    "RT64A6, false"
  })
  void 변경_행이_있고_최신_차수가_마감_전이며_취소가_아니고_해설이_없는_차수만_후보다(String bidNo, boolean expected) {
    // Given
    changedBid("RT64A1", NOW, null); // ① 마감이 지금과 같음
    changedBid("RT64A2", NOW.plusSeconds(1), null); // ② 마감 1초 뒤
    changedBid("RT64A3", null, LocalDateTime.of(2026, 12, 10, 12, 30)); // ③ 마감 없음, 개찰 12:30
    changedBid("RT64A4", null, null); // ④ 마감·개찰 없음
    changedBid("RT64A5", NOW.plusHours(1), null); // ⑤ 최신 차수(002)가 취소
    notice(
        "RT64A5", "002", "CANCELED", LocalDateTime.of(2026, 12, 9, 10, 0), NOW.plusHours(1), null);
    changedBid("RT64A6", NOW.plusHours(1), null); // ⑥ 해설 이미 있음
    note("RT64A6", "001");

    // When
    List<String> found = targetBidNos();

    // Then
    assertThat(found.contains(bidNo)).isEqualTo(expected);
  }

  // 2
  @Test
  void 변경_행이_있는_차수는_모두_후보이고_변경_행이_없는_000은_아니다() {
    // Given
    LocalDateTime reg = LocalDateTime.of(2026, 12, 9, 9, 0);
    notice("RT64B1", "000", "ACTIVE", reg, NOW.plusHours(3), null);
    notice("RT64B1", "001", "ACTIVE", reg.plusHours(1), NOW.plusHours(3), null);
    notice("RT64B1", "002", "ACTIVE", reg.plusHours(2), NOW.plusHours(3), null);
    change("RT64B1", "001", "000");
    change("RT64B1", "002", "001");

    // When
    List<String> keys = targetKeys();

    // Then
    assertThat(keys).containsExactlyInAnyOrder("RT64B1-001", "RT64B1-002");
  }

  // 3
  @Test
  void 등록_시각_최신순이고_같으면_공고번호_큰_것이_앞이며_등록_시각이_없으면_맨_뒤다() {
    // Given
    LocalDateTime close = NOW.plusHours(3);
    LocalDateTime prev = LocalDateTime.of(2026, 12, 8, 9, 0);
    String[] nos = {"RT64C1", "RT64CA", "RT64CB", "RT64C0"};
    LocalDateTime[] regs = {
      LocalDateTime.of(2026, 12, 9, 10, 0),
      LocalDateTime.of(2026, 12, 9, 11, 0),
      LocalDateTime.of(2026, 12, 9, 11, 0),
      null
    };
    for (int i = 0; i < nos.length; i++) {
      notice(nos[i], "000", "ACTIVE", prev, close, null);
      notice(nos[i], "001", "ACTIVE", regs[i], close, null);
      change(nos[i], "001", "000");
    }

    // When
    List<String> keys = targetKeys();

    // Then
    assertThat(keys).containsExactly("RT64CB-001", "RT64CA-001", "RT64C1-001", "RT64C0-001");
  }

  // 1 (#1184 리뷰 참고 1): 마감은 그 차수가 아니라 공고의 최신 차수로 본다
  @Test
  void 변경_행이_있는_앞_차수는_자기_마감이_지났어도_최신_차수가_마감_전이면_후보다() {
    // Given: 001(변경 행 있음, 마감 12/05) · 002(최신, 변경 행 없음, 마감 12/20)
    LocalDateTime reg = LocalDateTime.of(2026, 12, 1, 9, 0);
    notice("RT64D1", "000", "ACTIVE", reg, LocalDateTime.of(2026, 12, 5, 10, 0), null);
    notice("RT64D1", "001", "ACTIVE", reg.plusDays(1), LocalDateTime.of(2026, 12, 5, 10, 0), null);
    notice("RT64D1", "002", "ACTIVE", reg.plusDays(2), LocalDateTime.of(2026, 12, 20, 10, 0), null);
    change("RT64D1", "001", "000");

    // When
    List<String> keys = targetKeys();

    // Then
    assertThat(keys).containsExactly("RT64D1-001");
  }
}
