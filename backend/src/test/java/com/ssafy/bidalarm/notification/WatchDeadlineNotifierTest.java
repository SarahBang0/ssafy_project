package com.ssafy.bidalarm.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.notification.mapper.NotificationMapper;
import com.ssafy.bidalarm.notification.mapper.WatchDeadlineMapper;
import com.ssafy.bidalarm.notification.service.NotificationWriter;
import com.ssafy.bidalarm.notification.service.WatchDeadlineNotifier;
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

/** FR-NOTI-01.3 찜 공고 마감 D-3 알림. 고정 시계(KST 2026-12-07 10:00:00) + H2. */
@SpringBootTest
class WatchDeadlineNotifierTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String BID = "R26BK09100001";
  private static final long COMPANY_A = 9101;
  private static final long COMPANY_B = 9102;

  @Autowired WatchDeadlineMapper deadlineMapper;
  @Autowired NotificationMapper notificationMapper;
  @Autowired JdbcTemplate jdbc;

  private WatchDeadlineNotifier notifier;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (?, '가나다건설')", COMPANY_A);
    jdbc.update("INSERT INTO company (id, name) VALUES (?, '라마바건설')", COMPANY_B);
    member(9111, COMPANY_A, "ACTIVE");
    Clock clock = Clock.fixed(Instant.parse("2026-12-07T01:00:00Z"), KST);
    notifier =
        new WatchDeadlineNotifier(
            deadlineMapper, new NotificationWriter(notificationMapper, clock), clock);
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM notification");
    jdbc.update("DELETE FROM watch WHERE company_id IN (?, ?)", COMPANY_A, COMPANY_B);
    jdbc.update("DELETE FROM bid_notice WHERE bid_no LIKE 'R26BK091%'");
    jdbc.update("DELETE FROM bid WHERE bid_no LIKE 'R26BK091%'");
    jdbc.update("DELETE FROM pre_spec WHERE pre_spec_no = 'R26BD09100001'");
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

  private void notice(String bidNo, String ord, String status, String closeAt) {
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, close_at, raw_json,"
            + " collected_at) VALUES (?, ?, ?, '제목', ?, '{}', '2026-12-01 10:00:00')",
        bidNo,
        ord,
        status,
        closeAt);
  }

  private void watch(String bidNo) {
    jdbc.update(
        "INSERT INTO watch (company_id, bid_no, status, created_by, updated_by)"
            + " VALUES (?, ?, 'NOTICE', 9111, 9111)",
        COMPANY_A,
        bidNo);
  }

  /** 공고 하나(000차, ACTIVE)와 회사 A의 찜을 만든다. */
  private void watchedBid(String closeAt) {
    bid(BID);
    notice(BID, "000", "ACTIVE", closeAt);
    watch(BID);
  }

  private int count() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM notification", Integer.class);
  }

  // 1
  @Test
  void 마감이_사흘_뒤인_찜_공고는_공고번호를_대상으로_한_건_알린다() {
    // Given
    watchedBid("2026-12-10 18:00:00");

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isEqualTo(1);
    Map<String, Object> row = jdbc.queryForMap("SELECT * FROM notification");
    assertThat(row.get("TYPE")).isEqualTo("WATCH_DEADLINE");
    assertThat(row.get("TARGET_KEY")).isEqualTo(BID);
    assertThat(row.get("LINK_ID")).isEqualTo(BID);
    assertThat(row.get("CREATED_AT").toString()).startsWith("2026-12-07 10:00:00");
  }

  // 2
  @Test
  void 마감이_이틀_뒤이거나_오늘_저녁이어도_각각_한_건_알린다() {
    // Given
    watchedBid("2026-12-09 18:00:00");
    String today = "R26BK09100002";
    bid(today);
    notice(today, "000", "ACTIVE", "2026-12-07 18:00:00");
    watch(today);

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isEqualTo(2);
    assertThat(count()).isEqualTo(2);
  }

  // 3
  @Test
  void 마감이_나흘_뒤_자정이면_아직_알리지_않는다() {
    // Given
    watchedBid("2026-12-11 00:00:00");

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isZero();
  }

  // 4
  @Test
  void 이미_마감됐거나_지금과_같거나_마감이_비었으면_알리지_않는다() {
    // Given
    String[] closes = {"2026-12-07 09:59:00", "2026-12-07 10:00:00", null};
    for (int i = 0; i < closes.length; i++) {
      String no = "R26BK0910001" + i;
      bid(no);
      notice(no, "000", "ACTIVE", closes[i]);
      watch(no);
    }

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isZero();
  }

  // 5
  @Test
  void 포기한_찜_취소된_최신_차수_사전규격만_찜한_행은_알리지_않는다() {
    // Given
    String gaveUp = "R26BK09100021";
    bid(gaveUp);
    notice(gaveUp, "000", "ACTIVE", "2026-12-10 18:00:00");
    watch(gaveUp);
    jdbc.update("UPDATE watch SET gave_up_at = '2026-12-06 10:00:00' WHERE bid_no = ?", gaveUp);
    String canceled = "R26BK09100022";
    bid(canceled);
    notice(canceled, "000", "ACTIVE", "2026-12-10 18:00:00");
    notice(canceled, "001", "CANCELED", "2026-12-10 18:00:00");
    watch(canceled);
    jdbc.update(
        "INSERT INTO pre_spec (pre_spec_no, title, raw_json, collected_at)"
            + " VALUES ('R26BD09100001', '사전규격', '{}', '2026-12-01 09:00:00')");
    jdbc.update(
        "INSERT INTO watch (company_id, pre_spec_no, status, created_by, updated_by)"
            + " VALUES (?, 'R26BD09100001', 'PRE_SPEC', 9111, 9111)",
        COMPANY_A);

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isZero();
  }

  // 6
  @Test
  void 옛_차수_마감이_임박해도_최신_차수_마감이_멀면_알리지_않는다() {
    // Given
    bid(BID);
    notice(BID, "000", "ACTIVE", "2026-12-09 18:00:00");
    notice(BID, "001", "ACTIVE", "2026-12-20 18:00:00");
    watch(BID);

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isZero();
  }

  // 7
  @Test
  void 두_번_실행하면_두_번째는_0을_돌려주고_행은_하나다() {
    // Given
    watchedBid("2026-12-10 18:00:00");
    notifier.run();

    // When
    int second = notifier.run();

    // Then
    assertThat(second).isZero();
    assertThat(count()).isEqualTo(1);
  }

  // 8
  @Test
  void 알린_뒤_마감이_밀렸다가_다시_임박해도_다시_알리지_않는다() {
    // Given
    watchedBid("2026-12-10 18:00:00");
    notifier.run();
    notice(BID, "001", "ACTIVE", "2026-12-20 18:00:00");
    notifier.run();
    notice(BID, "002", "ACTIVE", "2026-12-10 18:00:00");

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isEqualTo(1);
  }

  // 9
  @Test
  void 찜한_회사의_ACTIVE_회원에게만_알리고_탈퇴_회원과_다른_회사는_받지_않는다() {
    // Given
    member(9112, COMPANY_A, "ACTIVE");
    member(9113, COMPANY_A, "INACTIVE");
    member(9121, COMPANY_B, "ACTIVE");
    watchedBid("2026-12-10 18:00:00");

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isEqualTo(2);
    List<Long> members =
        jdbc.queryForList("SELECT member_id FROM notification ORDER BY member_id", Long.class);
    assertThat(members).containsExactly(9111L, 9112L);
  }
}
