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

/** FR-NOTI-02.3 한 건 읽음 규칙. 고정 시계(KST 2026-12-07 10:00:00) + H2. */
@SpringBootTest
class NotificationReadServiceTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final AuthMember ME = new AuthMember(1, 10, "OWNER");
  private static final AuthMember WITHDRAWN = new AuthMember(4, 10, "OWNER");

  @Autowired MemberMapper memberMapper;
  @Autowired NotificationMapper notificationMapper;
  @Autowired JdbcTemplate jdbc;

  private NotificationReadService service;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "ACTIVE");
    insertMember(2, "ACTIVE");
    insertMember(4, "INACTIVE");
    Clock clock = Clock.fixed(Instant.parse("2026-12-07T01:00:00Z"), KST);
    service = new NotificationReadService(memberMapper, notificationMapper, clock);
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

  private void assertNotFound(long id, AuthMember who) {
    assertThatThrownBy(() -> service.markRead(who, id))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.NOTIFICATION_NOT_FOUND));
  }

  // 1
  @Test
  void 안_읽은_내_알림을_읽으면_read_at이_지금_시각이다() {
    // Given
    long id = insert(1, "A-000", null);

    // When
    service.markRead(ME, id);

    // Then
    assertThat(readAtOf(id)).isEqualTo("2026-12-07 10:00:00");
  }

  // 2
  @Test
  void 이미_읽은_알림을_다시_읽어도_read_at이_그대로다() {
    // Given
    long id = insert(1, "A-000", "2026-12-06 09:00:00");

    // When
    service.markRead(ME, id);

    // Then
    assertThat(readAtOf(id)).isEqualTo("2026-12-06 09:00:00");
  }

  // 3
  @Test
  void 없는_번호와_0과_음수는_NOTIFICATION_NOT_FOUND다() {
    // Given 알림 없음
    // When / Then
    assertNotFound(999999, ME);
    assertNotFound(0, ME);
    assertNotFound(-1, ME);
  }

  // 4
  @Test
  void 같은_회사_다른_회원의_알림은_NOT_FOUND이고_그대로_둔다() {
    // Given 회원 2의 안 읽은 알림
    long id = insert(2, "A-000", null);

    // When / Then
    assertNotFound(id, ME);
    assertThat(readAtOf(id)).isNull();
  }

  // 6
  @Test
  void 탈퇴한_회원이_부르면_UNAUTHORIZED다() {
    // Given 탈퇴 회원(4)의 알림
    long id = insert(4, "A-000", null);

    // When / Then
    assertThatThrownBy(() -> service.markRead(WITHDRAWN, id))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
  }
}
