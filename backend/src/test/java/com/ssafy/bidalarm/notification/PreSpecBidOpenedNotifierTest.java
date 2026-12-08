package com.ssafy.bidalarm.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.notification.mapper.NotificationMapper;
import com.ssafy.bidalarm.notification.mapper.PreSpecBidOpenedMapper;
import com.ssafy.bidalarm.notification.service.NotificationWriter;
import com.ssafy.bidalarm.notification.service.PreSpecBidOpenedNotifier;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-NOTI-01.2 찜한 사전규격의 본공고 공개 알림. 고정 시계(KST 2026-12-07 10:00:00) + H2. */
@SpringBootTest
class PreSpecBidOpenedNotifierTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String BID = "R26BK09200001";
  private static final String PRE = "R26BD09200001";
  private static final String WATCHED_AT = "2026-12-05 09:00:00";
  private static final long COMPANY_A = 9201;
  private static final long COMPANY_B = 9202;

  @Autowired PreSpecBidOpenedMapper openedMapper;
  @Autowired NotificationMapper notificationMapper;
  @Autowired JdbcTemplate jdbc;

  private PreSpecBidOpenedNotifier notifier;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (?, '가나다건설')", COMPANY_A);
    jdbc.update("INSERT INTO company (id, name) VALUES (?, '라마바건설')", COMPANY_B);
    member(9211, COMPANY_A, "ACTIVE");
    Clock clock = Clock.fixed(Instant.parse("2026-12-07T01:00:00Z"), KST);
    notifier =
        new PreSpecBidOpenedNotifier(
            openedMapper, new NotificationWriter(notificationMapper, clock), clock);
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM notification");
    jdbc.update("DELETE FROM watch WHERE company_id IN (?, ?)", COMPANY_A, COMPANY_B);
    jdbc.update("DELETE FROM bid_notice WHERE bid_no LIKE 'R26BK092%'");
    jdbc.update("DELETE FROM bid WHERE bid_no LIKE 'R26BK092%'");
    jdbc.update("DELETE FROM pre_spec WHERE pre_spec_no = ?", PRE);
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

  private void preSpec() {
    jdbc.update(
        "INSERT INTO pre_spec (pre_spec_no, title, raw_json, collected_at)"
            + " VALUES (?, '사전규격', '{}', '2026-12-01 09:00:00')",
        PRE);
  }

  private void bid() {
    jdbc.update("INSERT INTO bid (bid_no) VALUES (?)", BID);
  }

  private void notice(String ord, String noticedAt) {
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, noticed_at, raw_json,"
            + " collected_at) VALUES (?, ?, 'ACTIVE', '제목', ?, '{}', '2026-12-01 10:00:00')",
        BID,
        ord,
        noticedAt);
  }

  /** 회사의 찜 행 하나. bidNo·preNo 중 NULL이면 그쪽은 안 건다. */
  private void watch(long companyId, String bidNo, String preNo) {
    jdbc.update(
        "INSERT INTO watch (company_id, bid_no, pre_spec_no, status, created_by, updated_by,"
            + " created_at) VALUES (?, ?, ?, 'PRE_SPEC', 9211, 9211, ?)",
        companyId,
        bidNo,
        preNo,
        WATCHED_AT);
  }

  /** 사전규격·공고를 만들고 회사 A가 둘 다 연결해 찜한다. 000차 공고일시는 noticedAt. */
  private void linkedWatch(String noticedAt) {
    preSpec();
    bid();
    notice("000", noticedAt);
    watch(COMPANY_A, BID, PRE);
  }

  private int count() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM notification", Integer.class);
  }

  // 1
  @Test
  void 찜_이후_본공고가_공개되면_본공고번호를_대상으로_한_건_알린다() {
    // Given
    linkedWatch("2026-12-06 10:00:00");

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isEqualTo(1);
    Map<String, Object> row = jdbc.queryForMap("SELECT * FROM notification");
    assertThat(row.get("TYPE")).isEqualTo("PRE_SPEC_BID_OPENED");
    assertThat(row.get("TARGET_KEY")).isEqualTo(BID);
    assertThat(row.get("LINK_ID")).isEqualTo(BID);
    assertThat(row.get("CREATED_AT").toString()).startsWith("2026-12-07 10:00:00");
    assertThat(row.get("READ_AT")).isNull();
  }

  // 2 (회귀 보호: 0이 기대라 껍데기에서도 통과할 수 있음)
  @ParameterizedTest
  @CsvSource(
      value = {"2026-12-05 09:00:00", "2026-12-05 08:59:00", "NULL"},
      nullValues = "NULL")
  void 공고일시가_찜보다_이르거나_같거나_없으면_알리지_않는다(String noticedAt) {
    // Given
    linkedWatch(noticedAt);

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isZero();
  }

  // 3 (회귀 보호)
  @Test
  void 영차_공고일시가_찜보다_이르면_후속_차수만_늦어도_알리지_않는다() {
    // Given
    preSpec();
    bid();
    notice("000", "2026-12-05 08:00:00");
    notice("001", "2026-12-06 10:00:00");
    watch(COMPANY_A, BID, PRE);

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isZero();
  }

  // 4-1 (회귀 보호)
  @Test
  void 포기한_찜은_알리지_않는다() {
    // Given
    linkedWatch("2026-12-06 10:00:00");
    jdbc.update("UPDATE watch SET gave_up_at = '2026-12-06 12:00:00'");

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isZero();
  }

  // 4-2 (회귀 보호)
  @Test
  void 사전규격만_찜한_행은_알리지_않는다() {
    // Given
    preSpec();
    bid();
    notice("000", "2026-12-06 10:00:00");
    watch(COMPANY_A, null, PRE);

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isZero();
  }

  // 4-3 (회귀 보호)
  @Test
  void 공고만_찜한_행은_알리지_않는다() {
    // Given
    bid();
    notice("000", "2026-12-06 10:00:00");
    watch(COMPANY_A, BID, null);

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isZero();
  }

  // 5
  @Test
  void 두_번_실행하면_두_번째는_0을_돌려주고_행은_하나다() {
    // Given
    linkedWatch("2026-12-06 10:00:00");
    notifier.run();

    // When
    int second = notifier.run();

    // Then
    assertThat(second).isZero();
    assertThat(count()).isEqualTo(1);
  }

  // 6-1 (회귀 보호)
  @Test
  void 연결된_찜_행이_없으면_0이고_예외가_없다() {
    // Given: 찜 행 없음

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isZero();
  }

  // 6-2 (회귀 보호)
  @Test
  void 회사에_ACTIVE_회원이_없으면_0이고_예외가_없다() {
    // Given
    jdbc.update("UPDATE member SET status = 'INACTIVE' WHERE id = 9211");
    linkedWatch("2026-12-06 10:00:00");

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isZero();
    assertThat(count()).isZero();
  }

  // 7
  @Test
  void 찜한_회사의_ACTIVE_회원에게만_알리고_탈퇴_회원의_기존_알림은_남는다() {
    // Given
    member(9212, COMPANY_A, "ACTIVE");
    member(9213, COMPANY_A, "INACTIVE");
    member(9221, COMPANY_B, "ACTIVE");
    linkedWatch("2026-12-06 10:00:00");
    jdbc.update(
        "INSERT INTO notification (member_id, type, target_key, link_id, created_at)"
            + " VALUES (9213, 'PRE_SPEC_BID_OPENED', ?, ?, '2026-12-06 11:00:00')",
        BID,
        BID);

    // When
    int created = notifier.run();

    // Then
    assertThat(created).isEqualTo(2);
    List<Long> members =
        jdbc.queryForList("SELECT member_id FROM notification ORDER BY member_id", Long.class);
    assertThat(members).containsExactly(9211L, 9212L, 9213L);
    assertThat(
            jdbc.queryForObject(
                    "SELECT created_at FROM notification WHERE member_id = 9213",
                    java.sql.Timestamp.class)
                .toString())
        .startsWith("2026-12-06 11:00:00");
  }
}
