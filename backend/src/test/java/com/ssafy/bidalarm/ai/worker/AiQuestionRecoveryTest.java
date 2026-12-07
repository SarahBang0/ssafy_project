package com.ssafy.bidalarm.ai.worker;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-AI-01.12 켤 때 복구. 고정 시계(KST 2026-12-07 10:00:00) + H2. */
@SpringBootTest
class AiQuestionRecoveryTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 7, 10, 0, 0);

  @Autowired AiQuestionMapper mapper;
  @Autowired JdbcTemplate jdbc;

  private AiQuestionRecovery recovery;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'owner@member.test', 'x', '홍길동', 'OWNER', 'ACTIVE')");
    jdbc.update("INSERT INTO bid (bid_no) VALUES ('R26BK001')");
    Clock clock = Clock.fixed(Instant.parse("2026-12-07T01:00:00Z"), KST);
    recovery = new AiQuestionRecovery(mapper, clock);
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM ai_question");
    jdbc.update("DELETE FROM bid");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private long insert(String status, String question, String createdAt) {
    jdbc.update(
        "INSERT INTO ai_question (member_id, target_type, target_no, question, status, created_at)"
            + " VALUES (1, 'BID', 'R26BK001', ?, ?, ?)",
        question,
        status,
        createdAt);
    return jdbc.queryForObject("SELECT MAX(id) FROM ai_question", Long.class);
  }

  private String text(long id, String column) {
    return jdbc.queryForObject(
        "SELECT " + column + " FROM ai_question WHERE id = ?", String.class, id);
  }

  private LocalDateTime time(long id, String column) {
    return jdbc.query(
        "SELECT " + column + " FROM ai_question WHERE id = ?",
        rs -> {
          rs.next();
          return rs.getObject(1, LocalDateTime.class);
        },
        id);
  }

  // 1
  @Test
  void 켜진_시각_이전의_PENDING과_RUNNING은_SERVER_RESTARTED로_FAILED가_되고_2를_돌려준다() {
    // Given 09:59:59에 만든 PENDING·RUNNING
    long pending = insert("PENDING", "q1", "2026-12-07 09:59:59");
    long running = insert("RUNNING", "q2", "2026-12-07 09:59:59");

    // When
    int changed = recovery.recover();

    // Then
    assertThat(changed).isEqualTo(2);
    for (long id : new long[] {pending, running}) {
      assertThat(text(id, "status")).isEqualTo("FAILED");
      assertThat(text(id, "error_code")).isEqualTo("SERVER_RESTARTED");
      assertThat(time(id, "finished_at")).isEqualTo(NOW);
    }
  }

  // 2
  @Test
  void 켜진_시각과_같거나_이후에_만든_PENDING은_그대로_두고_0을_돌려준다() {
    // Given created_at 10:00:00 (경계)·10:00:01
    long atBoundary = insert("PENDING", "q1", "2026-12-07 10:00:00");
    long after = insert("PENDING", "q2", "2026-12-07 10:00:01");

    // When
    int changed = recovery.recover();

    // Then
    assertThat(changed).isZero();
    for (long id : new long[] {atBoundary, after}) {
      assertThat(text(id, "status")).isEqualTo("PENDING");
      assertThat(text(id, "error_code")).isNull();
      assertThat(time(id, "finished_at")).isNull();
    }
  }

  // 3
  @Test
  void 이미_끝난_DONE과_FAILED는_복구가_건드리지_않는다() {
    // Given 09:00의 DONE(답·끝 시각 있음)·FAILED(AI_TIMEOUT)
    long done = insert("DONE", "q1", "2026-12-07 09:00:00");
    jdbc.update(
        "UPDATE ai_question SET answer_json = '{\"answer\":\"a\"}',"
            + " finished_at = '2026-12-07 09:00:05' WHERE id = ?",
        done);
    long failed = insert("FAILED", "q2", "2026-12-07 09:00:00");
    jdbc.update(
        "UPDATE ai_question SET error_code = 'AI_TIMEOUT',"
            + " finished_at = '2026-12-07 09:00:05' WHERE id = ?",
        failed);

    // When
    recovery.recover();

    // Then
    assertThat(text(done, "status")).isEqualTo("DONE");
    assertThat(text(done, "error_code")).isNull();
    assertThat(text(done, "answer_json")).isEqualTo("{\"answer\":\"a\"}");
    assertThat(time(done, "finished_at")).isEqualTo(LocalDateTime.of(2026, 12, 7, 9, 0, 5));
    assertThat(text(failed, "status")).isEqualTo("FAILED");
    assertThat(text(failed, "error_code")).isEqualTo("AI_TIMEOUT");
    assertThat(time(failed, "finished_at")).isEqualTo(LocalDateTime.of(2026, 12, 7, 9, 0, 5));
  }
}
