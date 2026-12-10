package com.ssafy.bidalarm.notification.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.global.auth.AuthMember;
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

/** FR-BID-01.22 읽음 처리 뒤 「새 댓글」 안 읽은 수가 줄어든다. 고정 시계 + H2. */
@SpringBootTest
class NotificationCommentUnreadServiceTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final AuthMember ME = new AuthMember(1, 10, "OWNER");

  @Autowired MemberMapper memberMapper;
  @Autowired NotificationMapper notificationMapper;
  @Autowired JdbcTemplate jdbc;

  private NotificationReadService readService;
  private NotificationQueryService queryService;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'm1@member.test', 'x', '회원', 'OWNER', 'ACTIVE')");
    Clock clock = Clock.fixed(Instant.parse("2026-12-07T01:00:00Z"), KST);
    readService = new NotificationReadService(memberMapper, notificationMapper, clock);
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

  private long insertComment(String key) {
    jdbc.update(
        "INSERT INTO notification (member_id, type, target_key, link_id, read_at, created_at)"
            + " VALUES (1, 'COMMENT_NEW', ?, ?, NULL, '2026-12-07 09:00:00')",
        key,
        key);
    return jdbc.queryForObject("SELECT MAX(id) FROM notification", Long.class);
  }

  // 4
  @Test
  void 한_건_읽으면_1_모두_읽으면_0이_된다() {
    // Given 안 읽은 COMMENT_NEW 2
    long first = insertComment("C-1");
    insertComment("C-2");

    // When
    long before = queryService.unreadCount(ME).commentUnreadCount();
    readService.markRead(ME, first);
    long afterOne = queryService.unreadCount(ME).commentUnreadCount();
    readService.markAllRead(ME);
    long afterAll = queryService.unreadCount(ME).commentUnreadCount();

    // Then
    assertThat(before).isEqualTo(2);
    assertThat(afterOne).isEqualTo(1);
    assertThat(afterAll).isZero();
  }
}
