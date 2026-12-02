package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.bidalarm.bid.domain.CleanedBidNotice;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-DATA-01.4 (공고번호, 차수)로 중복 없이 저장 (upsert). H2(MySQL 모드) 통합 테스트. */
@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class BidNoticeSaverTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final LocalDateTime T1 = LocalDateTime.of(2026, 11, 30, 10, 0, 0);
  private static final LocalDateTime T2 = LocalDateTime.of(2026, 11, 30, 12, 0, 0);
  private static final String A = "R26BK01774687";
  private static final String B = "R26BK01773383";
  private static final String C = "R26BK01736987";

  /** 시각을 테스트에서 바꿀 수 있는 시계. */
  static class MutableClock extends Clock {
    private Instant now;

    void setKst(LocalDateTime kst) {
      this.now = kst.atZone(KST).toInstant();
    }

    @Override
    public ZoneId getZone() {
      return KST;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return now;
    }
  }

  @TestConfiguration
  static class ClockConfig {
    @Bean
    @Primary
    MutableClock testClock() {
      return new MutableClock();
    }
  }

  @Autowired BidNoticeSaver saver;
  @Autowired MutableClock clock;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    clock.setKst(T1);
  }

  /** 이 테스트는 커밋하므로, 같은 H2를 쓰는 다른 테스트 클래스에 행을 남기지 않는다. */
  @AfterEach
  void tearDown() {
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
  }

  // ---- 도우미 ----

  private static CleanedBidNotice notice(
      String bidNo, String bidOrd, String title, String rawJson) {
    return new CleanedBidNotice(
        bidNo,
        bidOrd,
        "등록공고",
        true,
        "R26BK00000001",
        title,
        "1001",
        "수요기관",
        "2002",
        "공고기관",
        1_000_000L,
        2_000_000L,
        LocalDateTime.of(2026, 11, 1, 9, 0, 0),
        LocalDateTime.of(2026, 12, 1, 10, 0, 0),
        LocalDateTime.of(2026, 12, 1, 11, 0, 0),
        LocalDateTime.of(2026, 11, 1, 8, 0, 0),
        "협상에 의한 계약",
        "낙030005",
        "협상에 의한 계약",
        "8111",
        "소프트웨어개발",
        "일반용역",
        "정보시스템",
        "https://www.g2b.go.kr/detail",
        rawJson);
  }

  private static CleanedBidNotice notice(String bidNo, String bidOrd, String title) {
    return notice(bidNo, bidOrd, title, "{\"a\":1}");
  }

  private int count(String table) {
    return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
  }

  private String titleOf(String bidNo, String bidOrd) {
    return jdbc.queryForObject(
        "SELECT title FROM bid_notice WHERE bid_no = ? AND bid_ord = ?",
        String.class,
        bidNo,
        bidOrd);
  }

  private void insertExisting(String bidNo, String bidOrd, String title) {
    jdbc.update("INSERT INTO bid (bid_no) VALUES (?)", bidNo);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, title, raw_json, collected_at)"
            + " VALUES (?, ?, ?, '{}', '2026-11-01 00:00:00')",
        bidNo,
        bidOrd,
        title);
  }

  // ---- 1 ----

  @Test
  void 빈_DB에_새_공고를_저장하면_bid와_bid_notice가_한_행씩_생기고_저장건수가_1이다() {
    SaveResult result = saver.save(List.of(notice(A, "000", "새 공고")));

    assertThat(result).isEqualTo(new SaveResult(1, 0, 1, 0));
    assertThat(count("bid")).isEqualTo(1);
    assertThat(count("bid_notice")).isEqualTo(1);
  }

  @Test
  void 새_공고의_status는_ACTIVE이고_칸_값과_collected_at이_넣은_대로_저장된다() {
    saver.save(List.of(notice(A, "000", "새 공고", "{\"a\":1}")));

    assertThat(jdbc.queryForObject("SELECT status FROM bid_notice", String.class))
        .isEqualTo("ACTIVE");
    assertThat(titleOf(A, "000")).isEqualTo("새 공고");
    assertThat(jdbc.queryForObject("SELECT is_renotice FROM bid_notice", Boolean.class)).isTrue();
    assertThat(jdbc.queryForObject("SELECT estimated_price FROM bid_notice", Long.class))
        .isEqualTo(1_000_000L);
    assertThat(jdbc.queryForObject("SELECT close_at FROM bid_notice", LocalDateTime.class))
        .isEqualTo(LocalDateTime.of(2026, 12, 1, 10, 0, 0));
    assertThat(jdbc.queryForObject("SELECT raw_json FROM bid_notice", String.class))
        .isEqualTo("{\"a\":1}");
    assertThat(jdbc.queryForObject("SELECT collected_at FROM bid_notice", LocalDateTime.class))
        .isEqualTo(T1);
  }

  // ---- 2 ----

  @Test
  void 같은_번호_차수를_다시_저장하면_행은_그대로고_공고명_원문_수집시각이_갱신되고_status는_유지된다() {
    saver.save(List.of(notice(A, "000", "처음 제목", "{\"v\":1}")));
    jdbc.update("UPDATE bid_notice SET status = 'CANCELED'");
    clock.setKst(T2);

    saver.save(List.of(notice(A, "000", "바뀐 제목", "{\"v\":2}")));

    assertThat(count("bid_notice")).isEqualTo(1);
    assertThat(titleOf(A, "000")).isEqualTo("바뀐 제목");
    assertThat(jdbc.queryForObject("SELECT raw_json FROM bid_notice", String.class))
        .isEqualTo("{\"v\":2}");
    assertThat(jdbc.queryForObject("SELECT collected_at FROM bid_notice", LocalDateTime.class))
        .isEqualTo(T2);
    assertThat(jdbc.queryForObject("SELECT status FROM bid_notice", String.class))
        .isEqualTo("CANCELED");
  }

  // ---- 3 ----

  @Test
  void 같은_공고번호의_다른_차수는_bid_notice_새_행이고_bid는_늘지_않는다() {
    saver.save(List.of(notice(A, "000", "차수0")));

    saver.save(List.of(notice(A, "001", "차수1")));

    assertThat(count("bid_notice")).isEqualTo(2);
    assertThat(count("bid")).isEqualTo(1);
  }

  // ---- 4 ----

  @Test
  void 차수_000과_0은_문자열이_다르므로_다른_행_두_개로_저장된다() {
    saver.save(List.of(notice(A, "000", "영영영"), notice(A, "0", "영")));

    assertThat(count("bid_notice")).isEqualTo(2);
  }

  // ---- 5 ----

  @Test
  void 같은_목록을_두_번_저장해도_bid와_bid_notice_행_수가_같다() {
    List<CleanedBidNotice> list =
        List.of(notice(A, "000", "가"), notice(B, "000", "나"), notice(C, "000", "다"));
    saver.save(list);
    int bidBefore = count("bid");
    int noticeBefore = count("bid_notice");

    saver.save(list);

    assertThat(count("bid")).isEqualTo(bidBefore).isEqualTo(3);
    assertThat(count("bid_notice")).isEqualTo(noticeBefore).isEqualTo(3);
  }

  // ---- 6 ----

  @Test
  void 한_목록_안에_같은_번호_차수가_두_번이면_한_행이고_나중_항목의_공고명이_남는다() {
    saver.save(List.of(notice(A, "000", "먼저 나온"), notice(A, "000", "나중에 나온")));

    assertThat(count("bid_notice")).isEqualTo(1);
    assertThat(titleOf(A, "000")).isEqualTo("나중에 나온");
  }

  // ---- 7 ----

  @Test
  void 공고명이_NULL인_공고는_건너뛰고_나머지만_저장하며_예외_없이_WARN에_공고번호를_남긴다(CapturedOutput output) {
    List<CleanedBidNotice> list =
        List.of(notice(A, "000", "정상1"), notice(B, "000", null), notice(C, "000", "정상2"));

    SaveResult[] holder = new SaveResult[1];
    assertThatCode(() -> holder[0] = saver.save(list)).doesNotThrowAnyException();

    assertThat(holder[0]).isEqualTo(new SaveResult(2, 1, 2, 0));
    assertThat(count("bid_notice")).isEqualTo(2);
    assertThat(output.getAll()).contains("WARN").contains(B);
  }

  @Test
  void 공고번호가_NULL인_공고는_건너뛰고_WARN에_목록_순번을_남긴다(CapturedOutput output) {
    // 순번은 1부터 센다 (정해지지 않은 부분, 보고 참고). 일곱 번째 항목이 공고번호 NULL.
    List<CleanedBidNotice> list = new ArrayList<>();
    for (int i = 1; i <= 6; i++) {
      list.add(notice("R26BK0000000" + i, "000", "정상" + i));
    }
    list.add(notice(null, "000", "번호없음"));
    list.add(notice("R26BK00000099", "000", "정상끝"));

    SaveResult result = saver.save(list);

    assertThat(result).isEqualTo(new SaveResult(7, 1, 7, 0));
    assertThat(output.getAll()).contains("WARN").contains("목록 순번 7");
  }

  // ---- 8 ----

  @Test
  void 목록_중_DB_오류가_나면_예외를_던지고_이번_저장으로_바뀐_행이_없다() {
    insertExisting(B, "000", "원래");
    List<CleanedBidNotice> list = List.of(notice(A, "000", "새 공고"), notice(B, "000", "바뀜", null));

    assertThatThrownBy(() -> saver.save(list)).isInstanceOf(DataAccessException.class);

    assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM bid WHERE bid_no = ?", Integer.class, A))
        .isZero();
    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM bid_notice WHERE bid_no = ?", Integer.class, A))
        .isZero();
    assertThat(titleOf(B, "000")).isEqualTo("원래");
  }

  // ---- 9 ----

  @Test
  void 빈_목록이면_저장건수_0_건너뜀_0이고_행이_없다() {
    SaveResult result = saver.save(List.of());

    assertThat(result).isEqualTo(new SaveResult(0, 0));
    assertThat(count("bid")).isZero();
    assertThat(count("bid_notice")).isZero();
  }

  // ---- FR-DATA-05.3 신규·변경 건수 ----

  private static CleanedBidNotice noticeClosingAt(String bidNo, LocalDateTime closeAt) {
    CleanedBidNotice base = notice(bidNo, "000", "공고");
    return new CleanedBidNotice(
        base.bidNo(),
        base.bidOrd(),
        base.noticeKind(),
        base.isRenotice(),
        base.prevBidNo(),
        base.title(),
        base.demandAgencyCode(),
        base.demandAgencyName(),
        base.noticeAgencyCode(),
        base.noticeAgencyName(),
        base.estimatedPrice(),
        base.budgetAmount(),
        base.noticedAt(),
        closeAt,
        base.openAt(),
        base.registeredAt(),
        base.contractMethod(),
        base.awardMethodCode(),
        base.awardMethodName(),
        base.categoryNo(),
        base.categoryName(),
        base.categoryLrgName(),
        base.categoryMidName(),
        base.detailUrl(),
        base.rawJson());
  }

  /** 예정가격·날짜·재공고 true가 채워지고 예산·이전 공고번호·개찰일시는 NULL인 공고. */
  private static CleanedBidNotice noticeWithNullColumns(String bidNo) {
    return new CleanedBidNotice(
        bidNo,
        "000",
        "등록공고",
        true,
        null,
        "공고",
        "1001",
        "수요기관",
        "2002",
        "공고기관",
        1_000_000L,
        null,
        LocalDateTime.of(2026, 11, 1, 9, 0, 0),
        LocalDateTime.of(2026, 12, 1, 10, 0, 0),
        null,
        LocalDateTime.of(2026, 11, 1, 8, 0, 0),
        "협상에 의한 계약",
        "낙030005",
        "협상에 의한 계약",
        "8111",
        "소프트웨어개발",
        "일반용역",
        "정보시스템",
        "https://www.g2b.go.kr/detail",
        "{\"a\":1}");
  }

  @Test
  void 빈_DB에_새_키_두_건을_저장하면_신규_2_변경_0이다() {
    SaveResult result = saver.save(List.of(notice(A, "000", "가"), notice(B, "000", "나")));

    assertThat(result).isEqualTo(new SaveResult(2, 0, 2, 0));
  }

  @Test
  void 같은_목록을_시계만_1분_뒤로_다시_저장하면_신규_변경_0이고_수집시각만_새_시각이다() {
    List<CleanedBidNotice> list = List.of(notice(A, "000", "가"), notice(B, "000", "나"));
    SaveResult first = saver.save(list);
    assertThat(first).isEqualTo(new SaveResult(2, 0, 2, 0));
    LocalDateTime later = T1.plusMinutes(1);
    clock.setKst(later);

    SaveResult result = saver.save(list);

    assertThat(result).isEqualTo(new SaveResult(2, 0, 0, 0));
    assertThat(jdbc.queryForList("SELECT collected_at FROM bid_notice", LocalDateTime.class))
        .containsExactly(later, later);
  }

  @Test
  void 같은_키에_입찰마감만_1시간_뒤로_바꿔_저장하면_변경_1이고_DB_입찰마감이_새_값이다() {
    saver.save(List.of(notice(A, "000", "공고")));
    LocalDateTime newClose = LocalDateTime.of(2026, 12, 1, 11, 0, 0);

    SaveResult result = saver.save(List.of(noticeClosingAt(A, newClose)));

    assertThat(result).isEqualTo(new SaveResult(1, 0, 0, 1));
    assertThat(jdbc.queryForObject("SELECT close_at FROM bid_notice", LocalDateTime.class))
        .isEqualTo(newClose);
  }

  @Test
  void 같은_공고번호의_새_차수를_저장하면_신규_1이다() {
    saver.save(List.of(notice(A, "000", "차수0")));

    SaveResult result = saver.save(List.of(notice(A, "001", "차수1")));

    assertThat(result).isEqualTo(new SaveResult(1, 0, 1, 0));
  }

  @Test
  void 공고명이_NULL인_건은_건너뜀이고_정상_건만_신규로_센다() {
    SaveResult result = saver.save(List.of(notice(A, "000", null), notice(B, "000", "정상")));

    assertThat(result).isEqualTo(new SaveResult(1, 1, 1, 0));
    assertThat(count("bid_notice")).isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM bid_notice WHERE bid_no = ?", Integer.class, A))
        .isZero();
  }

  @Test
  void 한_목록에_같은_키가_두_번_나오고_공고명이_다르면_신규_1_변경_1이다() {
    SaveResult result = saver.save(List.of(notice(A, "000", "먼저"), notice(A, "000", "나중")));

    assertThat(result).isEqualTo(new SaveResult(2, 0, 1, 1));
  }

  @Test
  void 한_목록에_같은_키가_같은_값으로_두_번_나오면_신규_1_변경_0이다() {
    SaveResult result = saver.save(List.of(notice(A, "000", "같은"), notice(A, "000", "같은")));

    assertThat(result).isEqualTo(new SaveResult(2, 0, 1, 0));
  }

  @Test
  void NULL_칸이_섞인_공고를_같은_값으로_다시_저장하면_변경이_아니다() {
    SaveResult first = saver.save(List.of(noticeWithNullColumns(A)));
    assertThat(first).isEqualTo(new SaveResult(1, 0, 1, 0));

    SaveResult result = saver.save(List.of(noticeWithNullColumns(A)));

    assertThat(result).isEqualTo(new SaveResult(1, 0, 0, 0));
  }

  @Test
  void 원문_raw_json만_다르면_변경이_아니지만_DB_원문은_새_값이다() {
    SaveResult first = saver.save(List.of(notice(A, "000", "공고", "{\"v\":1}")));
    assertThat(first).isEqualTo(new SaveResult(1, 0, 1, 0));

    SaveResult result = saver.save(List.of(notice(A, "000", "공고", "{\"v\":2}")));

    assertThat(result).isEqualTo(new SaveResult(1, 0, 0, 0));
    assertThat(jdbc.queryForObject("SELECT raw_json FROM bid_notice", String.class))
        .isEqualTo("{\"v\":2}");
  }
}
