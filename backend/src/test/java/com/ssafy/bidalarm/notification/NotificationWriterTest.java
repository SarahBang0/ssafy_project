package com.ssafy.bidalarm.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.bidalarm.notification.dto.NewNotification;
import com.ssafy.bidalarm.notification.mapper.NotificationMapper;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-NOTI-01.1 알림 저장. 고정 시계(KST 2026-12-07 10:00:00) + H2. */
@SpringBootTest
class NotificationWriterTest {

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
    Clock clock = Clock.fixed(Instant.parse("2026-12-07T01:00:00Z"), KST);
    writer = new NotificationWriter(mapper, clock);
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

  private NewNotification n(long memberId, String type, String key) {
    return new NewNotification(memberId, type, key, key);
  }

  private int count() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM notification", Integer.class);
  }

  // 1
  @Test
  void 빈_표에_한_건을_저장하면_1을_돌려주고_만든_시각과_안읽음_상태로_들어간다() {
    // Given
    NewNotification one = n(1, "WATCH_DEADLINE", BID);

    // When
    int saved = writer.saveAll(List.of(one));

    // Then
    assertThat(saved).isEqualTo(1);
    Map<String, Object> row = jdbc.queryForMap("SELECT * FROM notification");
    assertThat(row.get("CREATED_AT").toString()).startsWith("2026-12-07 10:00:00");
    assertThat(row.get("READ_AT")).isNull();
    assertThat(row.get("LINK_ID")).isEqualTo(BID);
  }

  // 2
  @Test
  void 같은_회원_종류_대상을_다시_저장하면_0을_돌려주고_행은_하나다() {
    // Given
    writer.saveAll(List.of(n(1, "WATCH_DEADLINE", BID)));

    // When
    int saved = writer.saveAll(List.of(n(1, "WATCH_DEADLINE", BID)));

    // Then
    assertThat(saved).isZero();
    assertThat(count()).isEqualTo(1);
  }

  // 3
  @Test
  void 회원만_종류만_대상만_다른_세_건은_모두_저장된다() {
    // Given
    writer.saveAll(List.of(n(1, "WATCH_DEADLINE", BID)));

    // When
    int saved =
        writer.saveAll(
            List.of(
                n(2, "WATCH_DEADLINE", BID),
                n(1, "WATCH_CHANGED", BID),
                n(1, "WATCH_DEADLINE", "R26BK00000001")));

    // Then
    assertThat(saved).isEqualTo(3);
    assertThat(count()).isEqualTo(4);
  }

  // 4
  @Test
  void 목록에_기존_것과_새것_중복이_섞여_있으면_새것_한_번씩만_저장된다() {
    // Given
    writer.saveAll(List.of(n(1, "WATCH_DEADLINE", BID)));

    // When 기존과 같음 1, 새것 2, 그 새것과 같음 1
    int saved =
        writer.saveAll(
            List.of(
                n(1, "WATCH_DEADLINE", BID),
                n(1, "COMMENT_NEW", "p1"),
                n(2, "COMMENT_NEW", "p1"),
                n(2, "COMMENT_NEW", "p1")));

    // Then
    assertThat(saved).isEqualTo(2);
    assertThat(count()).isEqualTo(3);
  }

  // 5
  @Test
  void 빈_목록을_저장하면_0을_돌려준다() {
    // Given
    List<NewNotification> empty = List.of();

    // When
    int saved = writer.saveAll(empty);

    // Then
    assertThat(saved).isZero();
  }

  // 6
  @Test
  void 없는_종류를_저장하면_조용히_넘기지_않고_DB_예외가_난다() {
    // Given
    NewNotification bad = n(1, "UNKNOWN", BID);

    // When / Then
    assertThatThrownBy(() -> writer.saveAll(List.of(bad)))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  // 7
  @Test
  void 없는_회원_id로_저장하면_DB_예외가_난다() {
    // Given
    NewNotification bad = n(999, "WATCH_DEADLINE", BID);

    // When / Then
    assertThatThrownBy(() -> writer.saveAll(List.of(bad)))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  // 8
  @Test
  void 회원을_지우면_그_회원의_알림도_같이_지워진다() {
    // Given
    for (String key : List.of(BID, "R26BK00000001")) {
      jdbc.update(
          "INSERT INTO notification (member_id, type, target_key, link_id, created_at)"
              + " VALUES (1, 'WATCH_DEADLINE', ?, ?, '2026-12-07 10:00:00')",
          key,
          key);
    }

    // When
    jdbc.update("DELETE FROM member WHERE id = 1");

    // Then
    assertThat(count()).isZero();
  }
}
