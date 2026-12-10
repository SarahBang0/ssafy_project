package com.ssafy.bidalarm.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.notification.dto.NewNotification;
import com.ssafy.bidalarm.notification.mapper.NotificationMapper;
import com.ssafy.bidalarm.notification.service.NotificationWriter;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-NOTI-04.2 끈 종류의 알림은 만들지 않기. 고정 시계(KST 2026-12-10 10:00:00) + H2. */
@SpringBootTest
class NotificationWriterMuteTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String BID = "R26BK01736987";

  @Autowired NotificationMapper mapper;
  @Autowired JdbcTemplate jdbc;

  private NotificationWriter writer;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'a@member.test', 'x', '홍길동', 'OWNER', 'ACTIVE')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (2, 10, 'b@member.test', 'x', '김철수', 'MEMBER', 'ACTIVE')");
    Clock clock = Clock.fixed(Instant.parse("2026-12-10T01:00:00Z"), KST);
    writer = new NotificationWriter(mapper, clock);
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM notification");
    jdbc.update("DELETE FROM notification_mute");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private NewNotification n(long memberId, String type, String key) {
    return new NewNotification(memberId, type, key, key);
  }

  private void mute(long memberId, String type) {
    jdbc.update(
        "INSERT INTO notification_mute (member_id, type, created_at)"
            + " VALUES (?, ?, '2026-12-10 09:00:00')",
        memberId,
        type);
  }

  private int count() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM notification", Integer.class);
  }

  // 1
  @Test
  void 한_회원이_끈_종류는_빠지고_다른_회원_것만_한_번에_저장된다() {
    // Given
    mute(1, "WATCH_DEADLINE");

    // When
    int saved = writer.saveAll(List.of(n(1, "WATCH_DEADLINE", BID), n(2, "WATCH_DEADLINE", BID)));

    // Then
    assertThat(saved).isEqualTo(1);
    assertThat(count()).isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM notification WHERE member_id = 2", Integer.class))
        .isEqualTo(1);
  }

  // 2
  @Test
  void 다른_종류만_끈_회원에게는_알림이_그대로_저장된다() {
    // Given
    mute(1, "COMMENT_NEW");

    // When
    int saved = writer.saveAll(List.of(n(1, "WATCH_DEADLINE", BID)));

    // Then
    assertThat(saved).isEqualTo(1);
    assertThat(count()).isEqualTo(1);
  }

  // 3~8
  @ParameterizedTest
  @ValueSource(
      strings = {
        "PRE_SPEC_BID_OPENED",
        "WATCH_DEADLINE",
        "WATCH_CHANGED",
        "WATCH_CANCELED",
        "COMMENT_NEW",
        "MATCH_NEW"
      })
  void 종류를_끈_회원에게는_그_종류_알림이_저장되지_않는다(String type) {
    // Given
    mute(1, type);

    // When
    int saved = writer.saveAll(List.of(n(1, type, BID)));

    // Then
    assertThat(saved).isZero();
    assertThat(count()).isZero();
  }

  // 9 회귀 보호
  @Test
  void 이미_받은_알림은_그_뒤_종류를_꺼도_남고_안읽은_수에_잡힌다() {
    // Given
    writer.saveAll(List.of(n(1, "WATCH_DEADLINE", BID)));

    // When
    mute(1, "WATCH_DEADLINE");

    // Then
    assertThat(count()).isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM notification WHERE member_id = 1 AND read_at IS NULL",
                Integer.class))
        .isEqualTo(1);
  }

  // 10
  @Test
  void 끈_동안_못_만든_알림은_다시_켠_뒤_같은_대상으로_저장하면_생긴다() {
    // Given
    mute(1, "WATCH_DEADLINE");
    int whileMuted = writer.saveAll(List.of(n(1, "WATCH_DEADLINE", BID)));
    jdbc.update("DELETE FROM notification_mute WHERE member_id = 1 AND type = 'WATCH_DEADLINE'");

    // When
    int saved = writer.saveAll(List.of(n(1, "WATCH_DEADLINE", BID)));

    // Then
    assertThat(whileMuted).isZero();
    assertThat(saved).isEqualTo(1);
    assertThat(count()).isEqualTo(1);
  }
}
