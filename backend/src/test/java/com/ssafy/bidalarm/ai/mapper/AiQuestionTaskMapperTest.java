package com.ssafy.bidalarm.ai.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.bidalarm.ai.dto.AiQuestionInsert;
import java.time.LocalDateTime;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-PRESPEC-02.4 ai_question.task 칸 (H2). */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AiQuestionTaskMapperTest {

  @Autowired AiQuestionMapper mapper;
  @Autowired DataSource dataSource;

  JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    jdbc = new JdbcTemplate(dataSource);
    jdbc.update("DELETE FROM ai_question");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'owner@member.test', 'x', '홍길동', 'OWNER', 'ACTIVE')");
  }

  // 케이스 8
  @Test
  void 기존_질문_접수_INSERT는_task가_CHAT으로_저장된다() {
    AiQuestionInsert insert =
        new AiQuestionInsert(1, "BID", "R26BK001", "질문", LocalDateTime.of(2026, 12, 7, 10, 0, 0));

    mapper.insert(insert);

    String task =
        jdbc.queryForObject(
            "SELECT task FROM ai_question WHERE id = ?", String.class, insert.getId());
    assertThat(task).isEqualTo("CHAT");
  }

  // 케이스 8
  @Test
  void task에_허용되지_않는_값을_넣으면_CHECK_제약으로_실패한다() {
    assertThatThrownBy(
            () ->
                jdbc.update(
                    "INSERT INTO ai_question (member_id, target_type, target_no, question, status,"
                        + " created_at, task) VALUES (1, 'BID', 'R26BK001', '질문', 'PENDING',"
                        + " '2026-12-07 10:00:00', 'OTHER')"))
        .isInstanceOf(DataIntegrityViolationException.class);
  }
}
