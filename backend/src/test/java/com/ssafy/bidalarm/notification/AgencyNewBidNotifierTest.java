package com.ssafy.bidalarm.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.notification.mapper.AgencyNewBidMapper;
import com.ssafy.bidalarm.notification.mapper.NotificationMapper;
import com.ssafy.bidalarm.notification.service.AgencyNewBidNotifier;
import com.ssafy.bidalarm.notification.service.NotificationWriter;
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

/** FR-FOLLOW-03.7 기관 새 공고 알림. 고정 시계(KST 2026-12-10 10:00:00) + H2. */
@SpringBootTest
class AgencyNewBidNotifierTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final long COMPANY = 9301;
  private static final long M1 = 9311;
  private static final long M2 = 9312;
  private static final String A1 = "RF37A1";
  private static final String A2 = "RF37A2";
  private static final String BID = "R26BK09300001";
  private static final String OLD_FOLLOW = "2026-12-01 09:00:00";

  @Autowired AgencyNewBidMapper agencyMapper;
  @Autowired NotificationMapper notificationMapper;
  @Autowired JdbcTemplate jdbc;

  private AgencyNewBidNotifier notifier;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (?, '가나다소프트')", COMPANY);
    member(M1, "ACTIVE");
    jdbc.update("INSERT INTO agency (code, name) VALUES (?, '가기관')", A1);
    jdbc.update("INSERT INTO agency (code, name) VALUES (?, '나기관')", A2);
    Clock clock = Clock.fixed(Instant.parse("2026-12-10T01:00:00Z"), KST);
    notifier =
        new AgencyNewBidNotifier(
            agencyMapper, new NotificationWriter(notificationMapper, clock), clock);
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM notification");
    jdbc.update("DELETE FROM notification_mute");
    jdbc.update("DELETE FROM agency_follow");
    jdbc.update("DELETE FROM bid_notice WHERE bid_no LIKE 'R26BK093%'");
    jdbc.update("DELETE FROM bid WHERE bid_no LIKE 'R26BK093%'");
    jdbc.update("DELETE FROM agency WHERE code LIKE 'RF37%'");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member WHERE company_id = ?", COMPANY);
    jdbc.update("DELETE FROM company WHERE id = ?", COMPANY);
  }

  private void member(long id, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, ?, ?, 'x', '회원', 'MEMBER', ?)",
        id,
        COMPANY,
        id + "@member.test",
        status);
  }

  private void follow(long memberId, String agencyCode, String createdAt) {
    jdbc.update(
        "INSERT INTO agency_follow (member_id, agency_id, created_at)"
            + " SELECT ?, id, ? FROM agency WHERE code = ?",
        memberId,
        createdAt,
        agencyCode);
  }

  /** 처음 수집 시각이 createdAt이고 000차 ACTIVE 차수의 수요기관 코드가 agencyCode인 공고. */
  private void bid(String bidNo, String createdAt, String agencyCode) {
    jdbc.update("INSERT INTO bid (bid_no, created_at) VALUES (?, ?)", bidNo, createdAt);
    notice(bidNo, "000", "ACTIVE", agencyCode, createdAt);
  }

  private void notice(
      String bidNo, String ord, String status, String agencyCode, String collectedAt) {
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, demand_agency_code,"
            + " close_at, raw_json, collected_at) VALUES (?, ?, ?, '공고', ?,"
            + " '2026-12-20 18:00:00', '{}', ?)",
        bidNo,
        ord,
        status,
        agencyCode,
        collectedAt);
  }

  private int count() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM notification", Integer.class);
  }

  // 1
  @Test
  void 정각_4시간_전에_처음_수집된_팔로우_기관_공고는_AGENCY_NEW_한_건을_알린다() {
    // Given
    follow(M1, A1, OLD_FOLLOW);
    bid(BID, "2026-12-10 06:00:00", A1);

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isEqualTo(1);
    Map<String, Object> row = jdbc.queryForMap("SELECT * FROM notification");
    assertThat(row.get("MEMBER_ID")).isEqualTo(M1);
    assertThat(row.get("TYPE")).isEqualTo("AGENCY_NEW");
    assertThat(row.get("TARGET_KEY")).isEqualTo(BID);
    assertThat(row.get("LINK_ID")).isEqualTo(BID);
  }

  // 2
  @Test
  void 오래된_공고_정정_차수만_새_공고_취소된_공고는_알리지_않는다() {
    // Given
    follow(M1, A1, OLD_FOLLOW);
    bid("R26BK09300011", "2026-12-10 05:59:59", A1);
    bid("R26BK09300012", "2026-12-09 09:00:00", A1);
    notice("R26BK09300012", "001", "ACTIVE", A1, "2026-12-10 09:00:00");
    bid("R26BK09300013", "2026-12-10 09:00:00", A1);
    notice("R26BK09300013", "001", "CANCELED", A1, "2026-12-10 09:30:00");

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isZero();
  }

  // 3
  @Test
  void 기관_코드가_비었거나_팔로우하지_않았거나_대소문자만_다르면_알리지_않는다() {
    // Given
    follow(M1, A1, OLD_FOLLOW);
    bid("R26BK09300021", "2026-12-10 09:00:00", null);
    bid("R26BK09300022", "2026-12-10 09:00:00", "");
    bid("R26BK09300023", "2026-12-10 09:00:00", "RF37A9");
    bid("R26BK09300024", "2026-12-10 09:00:00", "rf37a1");

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isZero();
  }

  // 4
  @Test
  void 공고가_팔로우_시각보다_1초_뒤일_때만_알리고_같거나_앞이면_알리지_않는다() {
    // Given: 공고 첫 수집 08:00:00
    member(M2, "ACTIVE");
    member(9313, "ACTIVE");
    bid(BID, "2026-12-10 08:00:00", A1);
    follow(M1, A1, "2026-12-10 08:00:00");
    follow(M2, A1, "2026-12-10 08:00:01");
    follow(9313, A1, "2026-12-10 07:59:59");

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isEqualTo(1);
    List<Long> members = jdbc.queryForList("SELECT member_id FROM notification", Long.class);
    assertThat(members).containsExactly(9313L);
  }

  // 5
  @Test
  void 팔로우한_회원이_INACTIVE면_알리지_않는다() {
    // Given
    member(M2, "INACTIVE");
    follow(M2, A1, OLD_FOLLOW);
    bid(BID, "2026-12-10 09:00:00", A1);

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isZero();
  }

  // 6
  @Test
  void 회원과_공고_쌍마다_한_건씩_알린다() {
    // Given: M1은 A1·A2, M2는 A1을 팔로우. A1 새 공고 3건, A2 새 공고 1건.
    member(M2, "ACTIVE");
    follow(M1, A1, OLD_FOLLOW);
    follow(M1, A2, OLD_FOLLOW);
    follow(M2, A1, OLD_FOLLOW);
    bid("R26BK09300061", "2026-12-10 09:00:00", A1);
    bid("R26BK09300062", "2026-12-10 09:00:00", A1);
    bid("R26BK09300063", "2026-12-10 09:00:00", A1);
    bid("R26BK09300064", "2026-12-10 09:00:00", A2);

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isEqualTo(7);
    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM notification WHERE member_id = ?", Integer.class, M1))
        .isEqualTo(4);
    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM notification WHERE member_id = ?", Integer.class, M2))
        .isEqualTo(3);
  }

  // 7
  @Test
  void 같은_시각으로_두_번_실행하면_두_번째는_0을_돌려주고_행은_그대로다() {
    // Given
    follow(M1, A1, OLD_FOLLOW);
    bid(BID, "2026-12-10 09:00:00", A1);
    notifier.run();

    // When
    int second = notifier.run();

    // Then
    assertThat(second).isZero();
    assertThat(count()).isEqualTo(1);
  }

  // 8
  @Test
  void 같은_공고에_맞춤_새_공고_알림이_이미_있어도_기관_알림은_따로_만든다() {
    // Given
    follow(M1, A1, OLD_FOLLOW);
    bid(BID, "2026-12-10 09:00:00", A1);
    jdbc.update(
        "INSERT INTO notification (member_id, type, target_key, link_id, read_at, created_at)"
            + " VALUES (?, 'MATCH_NEW', ?, ?, NULL, '2026-12-10 09:30:00')",
        M1,
        BID,
        BID);

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM notification WHERE type = 'AGENCY_NEW'", Integer.class))
        .isEqualTo(1);
    assertThat(count()).isEqualTo(2);
  }

  // 9
  @Test
  void AGENCY_NEW를_끈_회원은_받지_않고_다른_회원은_받는다() {
    // Given
    member(M2, "ACTIVE");
    follow(M1, A1, OLD_FOLLOW);
    follow(M2, A1, OLD_FOLLOW);
    bid(BID, "2026-12-10 09:00:00", A1);
    jdbc.update(
        "INSERT INTO notification_mute (member_id, type, created_at)"
            + " VALUES (?, 'AGENCY_NEW', '2026-12-09 09:00:00')",
        M1);

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isEqualTo(1);
    List<Long> members = jdbc.queryForList("SELECT member_id FROM notification", Long.class);
    assertThat(members).containsExactly(M2);
  }

  // 10-1
  @Test
  void 새_공고가_없으면_0을_돌려주고_예외도_없다() {
    // Given
    follow(M1, A1, OLD_FOLLOW);

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isZero();
  }

  // 10-2
  @Test
  void 팔로우가_없으면_0을_돌려주고_예외도_없다() {
    // Given
    bid(BID, "2026-12-10 09:00:00", A1);

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isZero();
  }
}
