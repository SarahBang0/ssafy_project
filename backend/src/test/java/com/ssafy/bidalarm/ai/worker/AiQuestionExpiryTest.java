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
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-AI-01.20 오래 걸린 질문 풀기. 고정 시계(KST 2026-12-10 10:00:00) + H2. 기준은 접수 시각이 지금 - 5분 이하. */
@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class AiQuestionExpiryTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 10, 0, 0);

  @Autowired AiQuestionMapper mapper;
  @Autowired JdbcTemplate jdbc;

  private AiQuestionExpiry expiry;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'owner@member.test', 'x', '홍길동', 'OWNER', 'ACTIVE')");
    jdbc.update("INSERT INTO bid (bid_no) VALUES ('R26BK001')");
    Clock clock = Clock.fixed(Instant.parse("2026-12-10T01:00:00Z"), KST);
    expiry = new AiQuestionExpiry(mapper, clock);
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

  private long insert(String task, String status, String createdAt) {
    jdbc.update(
        "INSERT INTO ai_question (member_id, target_type, target_no, task, question, status,"
            + " created_at) VALUES (1, 'BID', 'R26BK001', ?, 'q', ?, ?)",
        task,
        status,
        createdAt);
    return jdbc.queryForObject("SELECT MAX(id) FROM ai_question", Long.class);
  }

  private long insert(String status, String createdAt) {
    return insert("CHAT", status, createdAt);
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

  private void assertExpired(long id) {
    assertThat(text(id, "status")).isEqualTo("FAILED");
    assertThat(text(id, "error_code")).isEqualTo("AI_TIMEOUT");
    assertThat(time(id, "finished_at")).isEqualTo(NOW);
  }

  // 1
  @Test
  void 접수한지_5분_정각부터_FAILED_AI_TIMEOUT이_되고_4분59초는_그대로다() {
    // Given 지금(10:00:00) 기준 4:59 / 5:00 / 5:01 전에 접수한 PENDING
    long inside = insert("PENDING", "2026-12-10 09:55:01");
    long boundary = insert("PENDING", "2026-12-10 09:55:00");
    long outside = insert("PENDING", "2026-12-10 09:54:59");

    // When
    int changed = expiry.expire();

    // Then
    assertThat(changed).isEqualTo(2);
    assertThat(text(inside, "status")).isEqualTo("PENDING");
    assertThat(text(inside, "error_code")).isNull();
    assertThat(time(inside, "finished_at")).isNull();
    assertExpired(boundary);
    assertExpired(outside);
  }

  // 2
  @Test
  void 접수한지_5분_된_RUNNING도_FAILED_AI_TIMEOUT이_된다() {
    // Given 5분 전에 접수해 처리 중인 질문
    long running = insert("RUNNING", "2026-12-10 09:55:00");

    // When
    int changed = expiry.expire();

    // Then
    assertThat(changed).isEqualTo(1);
    assertThat(text(running, "status")).isEqualTo("FAILED");
    assertThat(text(running, "error_code")).isEqualTo("AI_TIMEOUT");
  }

  // 3
  @Test
  void 이미_끝난_DONE과_FAILED는_만료가_건드리지_않는다() {
    // Given 10분 전 DONE(답·끝 시각 있음)·FAILED(AI_FAILED)
    long done = insert("DONE", "2026-12-10 09:50:00");
    jdbc.update(
        "UPDATE ai_question SET answer_json = '{\"answer\":\"a\"}',"
            + " finished_at = '2026-12-10 09:50:05' WHERE id = ?",
        done);
    long failed = insert("FAILED", "2026-12-10 09:50:00");
    jdbc.update(
        "UPDATE ai_question SET error_code = 'AI_FAILED',"
            + " finished_at = '2026-12-10 09:50:05' WHERE id = ?",
        failed);

    // When
    int changed = expiry.expire();

    // Then
    assertThat(changed).isZero();
    assertThat(text(done, "status")).isEqualTo("DONE");
    assertThat(text(done, "error_code")).isNull();
    assertThat(time(done, "finished_at")).isEqualTo(LocalDateTime.of(2026, 12, 10, 9, 50, 5));
    assertThat(text(failed, "status")).isEqualTo("FAILED");
    assertThat(text(failed, "error_code")).isEqualTo("AI_FAILED");
    assertThat(time(failed, "finished_at")).isEqualTo(LocalDateTime.of(2026, 12, 10, 9, 50, 5));
  }

  // 4
  @Test
  void CHAT_CHECKLIST_QUALIFICATION_모두_6분_지나면_FAILED_AI_TIMEOUT이_된다() {
    // Given task가 다른 PENDING 세 건, 6분 전 접수
    long chat = insert("CHAT", "PENDING", "2026-12-10 09:54:00");
    long checklist = insert("CHECKLIST", "PENDING", "2026-12-10 09:54:00");
    long qualification = insert("QUALIFICATION", "PENDING", "2026-12-10 09:54:00");

    // When
    int changed = expiry.expire();

    // Then
    assertThat(changed).isEqualTo(3);
    assertExpired(chat);
    assertExpired(checklist);
    assertExpired(qualification);
  }

  // 6
  @Test
  void 만료된_PENDING_질문은_작업자가_claim해도_바뀐_행이_0이다() {
    // Given 6분 전 PENDING이었다가 만료된 질문
    long id = insert("PENDING", "2026-12-10 09:54:00");
    expiry.expire();

    // When
    int claimed = mapper.claim(id, NOW);

    // Then
    assertThat(claimed).isZero();
    assertThat(text(id, "status")).isEqualTo("FAILED");
    assertThat(text(id, "error_code")).isEqualTo("AI_TIMEOUT");
  }

  // 6
  @Test
  void 만료된_RUNNING_질문은_뒤늦게_markDone과_markFailed가_와도_AI_TIMEOUT이_그대로다() {
    // Given 6분 전 RUNNING이었다가 만료된 질문
    long id = insert("RUNNING", "2026-12-10 09:54:00");
    expiry.expire();

    // When 늦게 끝난 작업자가 완료·실패를 기록하려 한다
    mapper.markDone(id, "{\"answer\":\"a\"}", NOW, false, NOW.plusMinutes(1));
    mapper.markFailed(id, "AI_FAILED", NOW.plusMinutes(1));

    // Then
    assertThat(text(id, "status")).isEqualTo("FAILED");
    assertThat(text(id, "error_code")).isEqualTo("AI_TIMEOUT");
    assertThat(text(id, "answer_json")).isNull();
    assertThat(time(id, "finished_at")).isEqualTo(NOW);
  }

  // 리뷰 반영 (#1242 예진 참고 1): 1분마다 돌므로 바뀐 행이 없을 때 「만료 0건」 줄을 남기지 않는다
  @Test
  void 만료할_질문이_없으면_로그를_남기지_않고_만료한_행이_있으면_건수를_남긴다(CapturedOutput output) {
    // Given 만료할 질문이 없다
    // When
    expiry.expire();
    // Then
    assertThat(output.getAll()).doesNotContain("AI 질문 만료");

    // Given 6분 전 PENDING 하나
    insert("PENDING", "2026-12-10 09:54:00");
    // When
    expiry.expire();
    // Then
    assertThat(output.getAll()).contains("AI 질문 만료 1건");
  }
}
