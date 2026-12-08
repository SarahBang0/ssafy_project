package com.ssafy.bidalarm.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.notification.mapper.NotificationMapper;
import com.ssafy.bidalarm.notification.mapper.WatchChangeMapper;
import com.ssafy.bidalarm.notification.service.NotificationWriter;
import com.ssafy.bidalarm.notification.service.WatchChangeNotifier;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-NOTI-01.4 찜 공고 변경·취소 알림. 기본 상태: 회사 A의 ACTIVE 회원 1명이 2026-12-01 09:00에 찜. */
@SpringBootTest
class WatchChangeNotifierTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String BID = "R26BK01736987";
  private static final long COMPANY_A = 9201;
  private static final long COMPANY_B = 9202;
  private static final String WATCHED_AT = "2026-12-01 09:00:00";

  @Autowired WatchChangeMapper changeMapper;
  @Autowired NotificationMapper notificationMapper;
  @Autowired JdbcTemplate jdbc;

  private WatchChangeNotifier notifier;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (?, '가나다건설')", COMPANY_A);
    jdbc.update("INSERT INTO company (id, name) VALUES (?, '라마바건설')", COMPANY_B);
    member(9211, COMPANY_A, "ACTIVE");
    Clock clock = Clock.fixed(Instant.parse("2026-12-07T01:00:00Z"), KST);
    notifier =
        new WatchChangeNotifier(changeMapper, new NotificationWriter(notificationMapper, clock));
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM notification");
    jdbc.update("DELETE FROM watch WHERE company_id IN (?, ?)", COMPANY_A, COMPANY_B);
    jdbc.update("DELETE FROM bid_change WHERE bid_no = ? OR bid_no LIKE 'R26BK092%'", BID);
    jdbc.update("DELETE FROM bid_notice WHERE bid_no = ? OR bid_no LIKE 'R26BK092%'", BID);
    jdbc.update("DELETE FROM bid WHERE bid_no = ? OR bid_no LIKE 'R26BK092%'", BID);
    jdbc.update("DELETE FROM pre_spec WHERE pre_spec_no = 'R26BD09200001'");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member WHERE company_id IN (?, ?)", COMPANY_A, COMPANY_B);
    jdbc.update("DELETE FROM company WHERE id IN (?, ?)", COMPANY_A, COMPANY_B);
  }

  private void member(long id, long companyId, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, 'x', '회원', 'MEMBER', ?)",
        id,
        companyId,
        id + "@member.test",
        status);
  }

  private void bid(String bidNo) {
    jdbc.update("INSERT INTO bid (bid_no) VALUES (?)", bidNo);
  }

  private void notice(String bidNo, String ord, String status, String registeredAt) {
    notice(bidNo, ord, status, registeredAt, "2026-12-20 18:00:00", "2026-12-21 10:00:00");
  }

  private void notice(
      String bidNo, String ord, String status, String registeredAt, String closeAt, String openAt) {
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, close_at, open_at,"
            + " registered_at, raw_json, collected_at)"
            + " VALUES (?, ?, ?, '제목', ?, ?, ?, '{}', '2026-12-01 10:00:00')",
        bidNo,
        ord,
        status,
        closeAt,
        openAt,
        registeredAt);
  }

  private void change(String bidNo, String ord, String prevOrd, String type, String changedAt) {
    jdbc.update(
        "INSERT INTO bid_change (bid_no, bid_ord, prev_bid_ord, change_type, old_value,"
            + " new_value, changed_at) VALUES (?, ?, ?, ?, 'a', 'b', ?)",
        bidNo,
        ord,
        prevOrd,
        type,
        changedAt);
  }

  private void watch(String bidNo, String createdAt) {
    jdbc.update(
        "INSERT INTO watch (company_id, bid_no, status, created_by, updated_by, created_at)"
            + " VALUES (?, ?, 'NOTICE', 9211, 9211, ?)",
        COMPANY_A,
        bidNo,
        createdAt);
  }

  private int count() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM notification", Integer.class);
  }

  /** 000차 ACTIVE 공고와 기본 시각의 찜. */
  private void watchedBid() {
    bid(BID);
    notice(BID, "000", "ACTIVE", "2026-11-20 10:00:00");
    watch(BID, WATCHED_AT);
  }

  /** 취소 검증용: 000차 ACTIVE 뒤에 001차를 주어진 상태·등록 시각으로 두고 찜한다. 변경 행은 없다. */
  private void watchedBidWithOrd001(String bidNo, String status, String registeredAt) {
    bid(bidNo);
    notice(bidNo, "000", "ACTIVE", "2026-11-20 10:00:00");
    notice(bidNo, "001", status, registeredAt);
    watch(bidNo, WATCHED_AT);
  }

  // 1
  @Test
  void 한_차수에_변경_행이_여러_개여도_차수당_한_건만_알린다() {
    // Given
    watchedBid();
    notice(BID, "001", "ACTIVE", "2026-12-02 09:00:00");
    change(BID, "001", "000", "CLOSE_AT", "2026-12-02 09:00:00");
    change(BID, "001", "000", "OPEN_AT", "2026-12-02 09:00:00");

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isEqualTo(1);
    Map<String, Object> row = jdbc.queryForMap("SELECT * FROM notification");
    assertThat(row.get("TYPE")).isEqualTo("WATCH_CHANGED");
    assertThat(row.get("TARGET_KEY")).isEqualTo(NotificationKeys.bidOrd(BID, "001"));
    assertThat(row.get("LINK_ID")).isEqualTo(BID);
  }

  // 2
  @Test
  void 차수가_다르면_차수마다_따로_알린다() {
    // Given
    watchedBid();
    notice(BID, "001", "ACTIVE", "2026-12-02 09:00:00");
    notice(BID, "002", "ACTIVE", "2026-12-03 09:00:00");
    change(BID, "001", "000", "CLOSE_AT", "2026-12-02 09:00:00");
    change(BID, "001", "000", "OPEN_AT", "2026-12-02 09:00:00");
    change(BID, "002", "001", "TITLE", "2026-12-03 09:00:00");

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isEqualTo(2);
    List<String> targets =
        jdbc.queryForList("SELECT target_key FROM notification ORDER BY target_key", String.class);
    assertThat(targets)
        .containsExactly(NotificationKeys.bidOrd(BID, "001"), NotificationKeys.bidOrd(BID, "002"));
  }

  // 3
  @Test
  void 변경_시각이_찜_시각과_같거나_이전이거나_비었으면_알리지_않는다() {
    // Given
    String[] changedAts = {WATCHED_AT, "2026-11-30 09:00:00", null};
    for (int i = 0; i < changedAts.length; i++) {
      String no = "R26BK0920000" + i;
      bid(no);
      notice(no, "000", "ACTIVE", "2026-11-20 10:00:00");
      notice(no, "001", "ACTIVE", "2026-12-02 09:00:00");
      watch(no, WATCHED_AT);
      change(no, "001", "000", "CLOSE_AT", changedAts[i]);
    }

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isZero();
  }

  // 4
  @Test
  void 차수는_있지만_변경_행이_없으면_알리지_않는다() {
    // Given
    watchedBidWithOrd001(BID, "ACTIVE", "2026-12-02 09:00:00");

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isZero();
  }

  // 5
  @Test
  void 마감이_빈_공고의_개찰일_변경도_알린다() {
    // Given
    bid(BID);
    notice(BID, "000", "ACTIVE", "2026-11-20 10:00:00", null, "2026-12-21 10:00:00");
    notice(BID, "001", "ACTIVE", "2026-12-02 09:00:00", null, "2026-12-22 10:00:00");
    watch(BID, WATCHED_AT);
    change(BID, "001", "000", "OPEN_AT", "2026-12-02 09:00:00");

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isEqualTo(1);
    assertThat(jdbc.queryForObject("SELECT type FROM notification", String.class))
        .isEqualTo("WATCH_CHANGED");
  }

  // 6
  @Test
  void 찜_뒤_최신_차수가_취소되면_공고번호_차수를_대상으로_취소를_알린다() {
    // Given
    watchedBidWithOrd001(BID, "CANCELED", "2026-12-02 09:00:00");

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isEqualTo(1);
    Map<String, Object> row = jdbc.queryForMap("SELECT * FROM notification");
    assertThat(row.get("TYPE")).isEqualTo("WATCH_CANCELED");
    assertThat(row.get("TARGET_KEY")).isEqualTo(NotificationKeys.bidOrd(BID, "001"));
    assertThat(row.get("LINK_ID")).isEqualTo(BID);
  }

  // 7
  @Test
  void 취소_등록이_찜_시각과_같거나_비었거나_옛_차수만_취소면_취소를_알리지_않는다() {
    // Given
    watchedBidWithOrd001("R26BK09200010", "CANCELED", WATCHED_AT);
    watchedBidWithOrd001("R26BK09200011", "CANCELED", null);
    String oldCanceled = "R26BK09200012";
    bid(oldCanceled);
    notice(oldCanceled, "000", "CANCELED", "2026-12-02 09:00:00");
    notice(oldCanceled, "001", "ACTIVE", "2026-12-03 09:00:00");
    watch(oldCanceled, WATCHED_AT);

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isZero();
  }

  // 8
  @Test
  void 포기한_찜과_사전규격만_찜한_행은_변경도_취소도_알리지_않는다() {
    // Given
    String gaveUp = "R26BK09200020";
    bid(gaveUp);
    notice(gaveUp, "000", "ACTIVE", "2026-11-20 10:00:00");
    notice(gaveUp, "001", "ACTIVE", "2026-12-02 09:00:00");
    change(gaveUp, "001", "000", "CLOSE_AT", "2026-12-02 09:00:00");
    notice(gaveUp, "002", "CANCELED", "2026-12-03 09:00:00");
    watch(gaveUp, WATCHED_AT);
    jdbc.update("UPDATE watch SET gave_up_at = '2026-12-05 10:00:00' WHERE bid_no = ?", gaveUp);
    String preSpecOnly = "R26BK09200021";
    bid(preSpecOnly);
    notice(preSpecOnly, "000", "ACTIVE", "2026-11-20 10:00:00");
    notice(preSpecOnly, "001", "CANCELED", "2026-12-02 09:00:00");
    change(preSpecOnly, "001", "000", "CLOSE_AT", "2026-12-02 09:00:00");
    jdbc.update(
        "INSERT INTO pre_spec (pre_spec_no, title, raw_json, collected_at)"
            + " VALUES ('R26BD09200001', '사전규격', '{}', '2026-12-01 09:00:00')");
    jdbc.update(
        "INSERT INTO watch (company_id, pre_spec_no, status, created_by, updated_by, created_at)"
            + " VALUES (?, 'R26BD09200001', 'PRE_SPEC', 9211, 9211, ?)",
        COMPANY_A,
        WATCHED_AT);

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isZero();
  }

  // 9
  @Test
  void 두_번_실행하면_두_번째는_0을_돌려주고_행은_그대로다() {
    // Given
    watchedBid();
    notice(BID, "001", "ACTIVE", "2026-12-02 09:00:00");
    change(BID, "001", "000", "CLOSE_AT", "2026-12-02 09:00:00");
    String canceled = "R26BK09200030";
    watchedBidWithOrd001(canceled, "CANCELED", "2026-12-02 09:00:00");
    int first = notifier.run();

    // When
    int second = notifier.run();

    // Then
    assertThat(first).isEqualTo(2);
    assertThat(second).isZero();
    assertThat(count()).isEqualTo(2);
  }

  // 10
  @Test
  void 찜한_회사의_ACTIVE_회원에게만_알리고_탈퇴_회원과_다른_회사는_받지_않는다() {
    // Given
    member(9212, COMPANY_A, "ACTIVE");
    member(9213, COMPANY_A, "INACTIVE");
    member(9221, COMPANY_B, "ACTIVE");
    watchedBid();
    notice(BID, "001", "ACTIVE", "2026-12-02 09:00:00");
    change(BID, "001", "000", "CLOSE_AT", "2026-12-02 09:00:00");

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isEqualTo(2);
    List<Long> members =
        jdbc.queryForList("SELECT member_id FROM notification ORDER BY member_id", Long.class);
    assertThat(members).containsExactly(9211L, 9212L);
  }
}
