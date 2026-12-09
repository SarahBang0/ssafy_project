package com.ssafy.bidalarm.bid.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.bid.domain.BidNotice;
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

/** FR-AI-02.4 케이스 1~3. 요약 대상 공고 읽기. 고정 시각 2026-12-08 12:00 (KST). */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BidSummaryTargetsTest {

  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 8, 12, 0);
  private static final String PREFIX = "RT24";

  @Autowired BidSummaryMapper mapper;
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
      LocalDateTime noticedAt,
      LocalDateTime closeAt,
      LocalDateTime openAt) {
    jdbc.update(
        "INSERT INTO bid (bid_no) SELECT ? WHERE NOT EXISTS (SELECT 1 FROM bid WHERE bid_no = ?)",
        bidNo,
        bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, noticed_at, close_at, open_at,"
            + " raw_json, collected_at) VALUES (?, ?, ?, '제목', ?, ?, ?, '{}',"
            + " '2026-12-08 09:00:00')",
        bidNo,
        ord,
        status,
        noticedAt,
        closeAt,
        openAt);
  }

  private void summary(String bidNo, String ord) {
    jdbc.update(
        "INSERT INTO bid_summary (bid_no, bid_ord, lines_json, made_at) VALUES (?, ?, ?, ?)",
        bidNo,
        ord,
        "[\"가\",\"나\",\"다\"]",
        LocalDateTime.of(2026, 12, 8, 9, 0));
  }

  private List<String> targetKeys() {
    return mapper.findTargets(NOW, 50, 0).stream()
        .filter(n -> n.getBidNo().startsWith(PREFIX))
        .map(n -> n.getBidNo() + "-" + n.getBidOrd())
        .toList();
  }

  private List<String> targetBidNos() {
    return mapper.findTargets(NOW, 50, 0).stream()
        .map(BidNotice::getBidNo)
        .filter(no -> no.startsWith(PREFIX))
        .toList();
  }

  // 1
  @ParameterizedTest(name = "{0} -> 대상 {1}")
  @CsvSource({
    "RT24A1, false",
    "RT24A2, true",
    "RT24A3, true",
    "RT24A4, false",
    "RT24A5, false",
    "RT24A6, false"
  })
  void 마감_또는_개찰이_지금_이후이고_취소가_아니고_요약이_없는_최신_차수만_대상이다(String bidNo, boolean expected) {
    // Given
    LocalDateTime noticed = LocalDateTime.of(2026, 12, 8, 9, 0);
    // ① 마감이 지금과 같음
    notice("RT24A1", "000", "ACTIVE", noticed, NOW, null);
    // ② 마감이 1초 뒤
    notice("RT24A2", "000", "ACTIVE", noticed, NOW.plusSeconds(1), null);
    // ③ 마감 없음, 개찰 12:30
    notice("RT24A3", "000", "ACTIVE", noticed, null, LocalDateTime.of(2026, 12, 8, 12, 30));
    // ④ 마감·개찰 모두 없음
    notice("RT24A4", "000", "ACTIVE", noticed, null, null);
    // ⑤ 최신 차수가 취소, 앞 차수는 마감 전
    notice("RT24A5", "000", "ACTIVE", noticed, NOW.plusHours(1), null);
    notice("RT24A5", "001", "CANCELED", noticed, NOW.plusHours(1), null);
    // ⑥ 최신 차수에 요약 있음
    notice("RT24A6", "000", "ACTIVE", noticed, NOW.plusHours(1), null);
    summary("RT24A6", "000");

    // When
    List<String> found = targetBidNos();

    // Then
    assertThat(found.contains(bidNo)).isEqualTo(expected);
  }

  // 2
  @Test
  void 정정으로_새_차수가_생기면_요약이_있던_앞_차수가_아니라_새_차수가_대상이다() {
    // Given
    LocalDateTime noticed = LocalDateTime.of(2026, 12, 8, 9, 0);
    notice("RT24B1", "000", "ACTIVE", noticed, NOW.plusHours(2), null);
    summary("RT24B1", "000");
    notice("RT24B1", "001", "ACTIVE", noticed, NOW.plusHours(2), null);

    // When
    List<String> keys = targetKeys();

    // Then
    assertThat(keys).containsExactly("RT24B1-001");
  }

  // 3
  @Test
  void 공고일시_최신순이고_같으면_공고번호_큰_것이_앞이며_공고일시가_없으면_맨_뒤다() {
    // Given
    LocalDateTime close = NOW.plusHours(3);
    notice("RT24C1", "000", "ACTIVE", LocalDateTime.of(2026, 12, 8, 10, 0), close, null);
    notice("RT24CA", "000", "ACTIVE", LocalDateTime.of(2026, 12, 8, 11, 0), close, null);
    notice("RT24CB", "000", "ACTIVE", LocalDateTime.of(2026, 12, 8, 11, 0), close, null);
    notice("RT24C0", "000", "ACTIVE", null, close, null);

    // When
    List<String> keys = targetKeys();

    // Then
    assertThat(keys).containsExactly("RT24CB-000", "RT24CA-000", "RT24C1-000", "RT24C0-000");
  }
}
