package com.ssafy.bidalarm.ai.controller;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** FR-PRESPEC-02.5 케이스 10. GET /api/ai/questions/{questionId} 응답에 task·sections. */
@SpringBootTest
@AutoConfigureMockMvc
class AiQuestionChecklistGetControllerTest {

  private static final String CHECKLIST_JSON =
      "{\"sections\":[{\"name\":\"제출 서류\",\"items\":[\"사업자등록증 [근거 1]\"]},"
          + "{\"name\":\"투입 인력\",\"items\":[]},"
          + "{\"name\":\"수행 실적\",\"items\":[]}],"
          + "\"citations\":[],\"notice\":null,\"docNotice\":null}";

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'owner@member.test', 'x', '홍길동', 'OWNER', 'ACTIVE')");
    jdbc.update(
        "INSERT INTO pre_spec (pre_spec_no, title, raw_json, collected_at)"
            + " VALUES ('R26BD001', '사전규격', '{}', '2026-12-01 09:00:00')");
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM ai_question");
    jdbc.update("DELETE FROM pre_spec");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  // 10
  @Test
  void 끝난_CHECKLIST_질문을_조회하면_task와_sections가_나오고_answer는_null이다() throws Exception {
    // Given
    jdbc.update(
        "INSERT INTO ai_question (member_id, target_type, target_no, task, question, status,"
            + " answer_json, collected_at, created_at, finished_at)"
            + " VALUES (1, 'PRE_SPEC', 'R26BD001', 'CHECKLIST', '질문', 'DONE', ?,"
            + " CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
        CHECKLIST_JSON);
    long id = jdbc.queryForObject("SELECT MAX(id) FROM ai_question", Long.class);
    String bearer = "Bearer " + accessTokenProvider.issue(1, 10, "OWNER").token();

    // When / Then
    mockMvc
        .perform(get("/api/ai/questions/" + id).header("Authorization", bearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.task").value("CHECKLIST"))
        .andExpect(jsonPath("$.data.sections[0].name").value("제출 서류"))
        .andExpect(jsonPath("$.data.answer").value(nullValue()));
  }
}
