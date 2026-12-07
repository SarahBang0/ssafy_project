package com.ssafy.bidalarm.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-NOTI-02.2 내 안 읽은 알림 수 규칙. */
@SpringBootTest
class NotificationUnreadCountServiceTest {

  private static final AuthMember ME = new AuthMember(1, 10, "OWNER");
  private static final AuthMember WITHDRAWN = new AuthMember(4, 10, "OWNER");

  @Autowired NotificationQueryService service;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1, "ACTIVE");
    insertMember(2, "ACTIVE");
    insertMember(4, "INACTIVE");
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

  private long insert(long memberId, String key, boolean read) {
    jdbc.update(
        "INSERT INTO notification (member_id, type, target_key, link_id, read_at, created_at)"
            + " VALUES (?, 'WATCH_DEADLINE', ?, ?, ?, '2026-12-07 09:00:00')",
        memberId,
        key,
        key,
        read ? "2026-12-07 09:30:00" : null);
    return jdbc.queryForObject("SELECT MAX(id) FROM notification", Long.class);
  }

  // 1
  @Test
  void 안_읽음_3_읽음_2면_안_읽은_수는_3이다() {
    // Given
    insert(1, "A-000", false);
    insert(1, "B-000", false);
    insert(1, "C-000", false);
    insert(1, "D-000", true);
    insert(1, "E-000", true);

    // When
    long count = service.unreadCount(ME).unreadCount();

    // Then
    assertThat(count).isEqualTo(3);
  }

  // 2
  @Test
  void 알림이_없거나_모두_읽었으면_0이다() {
    // Given 알림 없음
    // When
    long none = service.unreadCount(ME).unreadCount();
    insert(1, "A-000", true);
    insert(1, "B-000", true);
    long allRead = service.unreadCount(ME).unreadCount();

    // Then
    assertThat(none).isZero();
    assertThat(allRead).isZero();
  }

  // 3
  @Test
  void 같은_회사_다른_회원의_안_읽음은_세지_않는다() {
    // Given 내 안 읽음 1, 회원 2의 안 읽음 2
    insert(1, "A-000", false);
    insert(2, "B-000", false);
    insert(2, "C-000", false);

    // When
    long count = service.unreadCount(ME).unreadCount();

    // Then
    assertThat(count).isEqualTo(1);
  }

  // 4
  @Test
  void 한_건을_읽음_처리하면_다시_부를_때_하나_줄어든다() {
    // Given 안 읽음 3
    long first = insert(1, "A-000", false);
    insert(1, "B-000", false);
    insert(1, "C-000", false);
    long before = service.unreadCount(ME).unreadCount();

    // When
    jdbc.update("UPDATE notification SET read_at = '2026-12-07 10:00:00' WHERE id = ?", first);
    long after = service.unreadCount(ME).unreadCount();

    // Then
    assertThat(before).isEqualTo(3);
    assertThat(after).isEqualTo(2);
  }

  // 6
  @Test
  void 탈퇴한_회원이_부르면_UNAUTHORIZED다() {
    // Given 탈퇴 회원(4)
    // When / Then
    assertThatThrownBy(() -> service.unreadCount(WITHDRAWN))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
  }
}
