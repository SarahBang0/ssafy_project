package com.ssafy.bidalarm.notification.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-BID-01.22 안 읽은 「새 댓글」 알림 수 쿼리 (H2). */
@SpringBootTest
class NotificationCommentUnreadMapperTest {

  @Autowired NotificationMapper mapper;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    insertMember(1);
    insertMember(2);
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

  private void insertMember(long id) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, 10, ?, 'x', '회원', 'OWNER', 'ACTIVE')",
        id,
        "m" + id + "@member.test");
  }

  private void insert(long memberId, String type, String key, boolean read) {
    jdbc.update(
        "INSERT INTO notification (member_id, type, target_key, link_id, read_at, created_at)"
            + " VALUES (?, ?, ?, ?, ?, '2026-12-07 09:00:00')",
        memberId,
        type,
        key,
        key,
        read ? "2026-12-07 09:30:00" : null);
  }

  // 1
  @Test
  void 안_읽은_새_댓글만_세고_전체_안_읽은_수는_따로_센다() {
    // Given
    insert(1, "COMMENT_NEW", "C-1", false);
    insert(1, "COMMENT_NEW", "C-2", false);
    insert(1, "COMMENT_NEW", "C-3", true);
    insert(1, "WATCH_DEADLINE", "W-1", false);
    insert(1, "WATCH_DEADLINE", "W-2", false);
    insert(1, "WATCH_DEADLINE", "W-3", false);

    // When
    long comment = mapper.countUnreadByType(1, "COMMENT_NEW");
    long all = mapper.countUnread(1);

    // Then
    assertThat(comment).isEqualTo(2);
    assertThat(all).isEqualTo(5);
  }

  // 2
  @Test
  void 알림이_없거나_모두_읽었으면_둘_다_0이다() {
    // Given 알림 없음
    // When
    long none = mapper.countUnreadByType(1, "COMMENT_NEW");
    insert(1, "COMMENT_NEW", "C-1", true);
    insert(1, "WATCH_DEADLINE", "W-1", true);
    long commentAfter = mapper.countUnreadByType(1, "COMMENT_NEW");
    long allAfter = mapper.countUnread(1);

    // Then
    assertThat(none).isZero();
    assertThat(commentAfter).isZero();
    assertThat(allAfter).isZero();
  }

  // 3
  @Test
  void 남의_안_읽은_새_댓글은_내_수에_세지_않는다() {
    // Given 회원 2의 안 읽은 COMMENT_NEW 2
    insert(2, "COMMENT_NEW", "C-1", false);
    insert(2, "COMMENT_NEW", "C-2", false);

    // When
    long comment = mapper.countUnreadByType(1, "COMMENT_NEW");

    // Then
    assertThat(comment).isZero();
  }
}
