package com.ssafy.bidalarm.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import com.ssafy.bidalarm.member.mapper.MemberMapper;
import com.ssafy.bidalarm.notification.mapper.NotificationMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-NOTI-02.4 모두 읽음 규칙. 고정 시계(KST 2026-12-07 10:00:00) + H2. */
@SpringBootTest
class NotificationReadAllServiceTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final AuthMember ME = new AuthMember(1, 10, "OWNER");
  private static final AuthMember WITHDRAWN = new AuthMember(4, 10, "OWNER");

  @Autowired MemberMapper memberMapper;
  @Autowired NotificationMapper notificationMapper;
  @Autowired JdbcTemplate jdbc;

  private NotificationReadService service;
  private NotificationQueryService queryService;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "ACTIVE");
    insertMember(2, "ACTIVE");
    insertMember(4, "INACTIVE");
    Clock clock = Clock.fixed(Instant.parse("2026-12-07T01:00:00Z"), KST);
    service = new NotificationReadService(memberMapper, notificationMapper, clock);
    queryService = new NotificationQueryService(memberMapper, notificationMapper);
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM notification");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertMember(long id, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, 10, ?, 'x', '회원', 'OWNER', ?)",
        id,
        "m" + id + "@member.test",
        status);
  }

  private long insert(long memberId, String key, String readAt) {
    jdbc.update(
        "INSERT INTO notification (member_id, type, target_key, link_id, read_at, created_at)"
            + " VALUES (?, 'WATCH_DEADLINE', ?, ?, ?, '2026-12-05 09:00:00')",
        memberId,
        key,
        key,
        readAt);
    return jdbc.queryForObject("SELECT MAX(id) FROM notification", Long.class);
  }

  private String readAtOf(long id) {
    return jdbc.queryForObject(
        "SELECT FORMATDATETIME(read_at, 'yyyy-MM-dd HH:mm:ss') FROM notification WHERE id = ?",
        String.class,
        id);
  }

  // 1
  @Test
  void 안_읽은_내_알림_셋을_모두_읽으면_3건이_바뀌고_이미_읽은_것은_그대로다() {
    // Given 안 읽음 3, 12/06 09:00에 읽은 1
    long a = insert(1, "A-000", null);
    long b = insert(1, "A-001", null);
    long c = insert(1, "A-002", null);
    long read = insert(1, "A-003", "2026-12-06 09:00:00");

    // When
    int updated = service.markAllRead(ME).updatedCount();

    // Then
    assertThat(updated).isEqualTo(3);
    assertThat(readAtOf(a)).isEqualTo("2026-12-07 10:00:00");
    assertThat(readAtOf(b)).isEqualTo("2026-12-07 10:00:00");
    assertThat(readAtOf(c)).isEqualTo("2026-12-07 10:00:00");
    assertThat(readAtOf(read)).isEqualTo("2026-12-06 09:00:00");
  }

  // 2
  @Test
  void 안_읽은_알림이_없으면_updatedCount가_0이다() {
    // Given 알림 없음
    // When
    int updated = service.markAllRead(ME).updatedCount();

    // Then
    assertThat(updated).isZero();
  }

  // 3
  @Test
  void 같은_회사_다른_회원의_안_읽은_알림은_그대로_둔다() {
    // Given 회원 2의 안 읽은 알림 2
    long x = insert(2, "A-000", null);
    long y = insert(2, "A-001", null);

    // When
    service.markAllRead(ME);

    // Then
    assertThat(readAtOf(x)).isNull();
    assertThat(readAtOf(y)).isNull();
  }

  // 4
  @Test
  void 모두_읽은_뒤_안_읽은_수는_0이다() {
    // Given 안 읽음 3
    insert(1, "A-000", null);
    insert(1, "A-001", null);
    insert(1, "A-002", null);

    // When
    service.markAllRead(ME);

    // Then
    assertThat(queryService.unreadCount(ME).unreadCount()).isZero();
  }

  // 6
  @Test
  void 탈퇴한_회원이_부르면_UNAUTHORIZED다() {
    // Given 탈퇴 회원(4)
    // When / Then
    assertThatThrownBy(() -> service.markAllRead(WITHDRAWN))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
  }
}
