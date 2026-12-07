package com.ssafy.bidalarm.ai.worker;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-AI-01.10 7일 지난 질문 정리. 고정 시계(KST 2026-12-07 10:00:00) + H2. 기준은 지금 - 168시간 이하. */
@SpringBootTest
class AiQuestionCleanupTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");

  @Autowired AiQuestionMapper mapper;
  @Autowired JdbcTemplate jdbc;

  private AiQuestionCleanup cleanup;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'owner@member.test', 'x', '홍길동', 'OWNER', 'ACTIVE')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (2, 10, 'gone@member.test', 'x', '김탈퇴', 'MEMBER', 'INACTIVE')");
    jdbc.update("INSERT INTO bid (bid_no) VALUES ('R26BK001')");
    Clock clock = Clock.fixed(Instant.parse("2026-12-07T01:00:00Z"), KST);
    cleanup = new AiQuestionCleanup(mapper, clock);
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

  private long insert(long memberId, String status, String question, String createdAt) {
    jdbc.update(
        "INSERT INTO ai_question (member_id, target_type, target_no, question, status, created_at)"
            + " VALUES (?, 'BID', 'R26BK001', ?, ?, ?)",
        memberId,
        question,
        status,
        createdAt);
    return jdbc.queryForObject("SELECT MAX(id) FROM ai_question", Long.class);
  }

  private List<Long> remainingIds() {
    return jdbc.queryForList("SELECT id FROM ai_question ORDER BY id", Long.class);
  }

  // 1
  @Test
  void 만든지_168시간_이하인_질문부터_지우고_167시간59분은_남기며_2를_돌려준다() {
    // Given 지금(12-07 10:00) 기준 167h59m 전 / 168h 전 / 168h1m 전
    long inside = insert(1, "DONE", "q1", "2026-11-30 10:01:00");
    insert(1, "DONE", "q2", "2026-11-30 10:00:00");
    insert(1, "DONE", "q3", "2026-11-30 09:59:00");

    // When
    int deleted = cleanup.cleanup();

    // Then
    assertThat(deleted).isEqualTo(2);
    assertThat(remainingIds()).containsExactly(inside);
  }

  // 2
  @Test
  void 상태와_상관없이_168시간_넘은_질문은_모두_지워진다() {
    // Given 168시간 넘은 PENDING·RUNNING·DONE·FAILED
    insert(1, "PENDING", "q1", "2026-11-29 10:00:00");
    insert(1, "RUNNING", "q2", "2026-11-29 10:00:00");
    insert(1, "DONE", "q3", "2026-11-29 10:00:00");
    insert(1, "FAILED", "q4", "2026-11-29 10:00:00");

    // When
    int deleted = cleanup.cleanup();

    // Then
    assertThat(deleted).isEqualTo(4);
    assertThat(remainingIds()).isEmpty();
  }

  // 3
  @Test
  void 탈퇴한_회원의_질문도_168시간_넘은_것만_지워진다() {
    // Given INACTIVE 회원의 168시간 넘은 질문·7일 안 질문
    insert(2, "DONE", "old", "2026-11-29 10:00:00");
    long recent = insert(2, "DONE", "recent", "2026-12-05 10:00:00");

    // When
    int deleted = cleanup.cleanup();

    // Then
    assertThat(deleted).isEqualTo(1);
    assertThat(remainingIds()).containsExactly(recent);
  }
}
