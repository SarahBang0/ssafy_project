package com.ssafy.bidalarm.ai.controller;

import static org.hamcrest.Matchers.hasKey;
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

/** FR-BID-06.8 케이스 8~10. GET /api/ai/questions/{questionId} 응답에 task·items. */
@SpringBootTest
@AutoConfigureMockMvc
class AiQuestionQualificationGetControllerTest {

  private static final String QUALIFICATION_JSON =
      "{\"items\":[{\"name\":\"직접생산 확인\",\"requirement\":\"직접생산확인증명서 보유\","
          + "\"companyValue\":\"직접생산 예\",\"status\":\"MET\",\"citations\":[1]}],"
          + "\"citations\":[{\"n\":1,\"title\":\"공고문.pdf\",\"location\":\"2쪽\",\"url\":null}],"
          + "\"notice\":\"참고용 안내\",\"docNotice\":null}";
  private static final String ANSWER_JSON =
      "{\"answer\":\"마감은 12월 10일이에요\",\"citations\":[],\"notice\":null,\"docNotice\":null}";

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
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (2, 10, 'other@member.test', 'x', '김철수', 'MEMBER', 'ACTIVE')");
    jdbc.update("INSERT INTO bid (bid_no) VALUES ('R26BK001')");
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

  private long insertDone(long memberId, String task, String answerJson) {
    jdbc.update(
        "INSERT INTO ai_question (member_id, target_type, target_no, task, question, status,"
            + " answer_json, canceled, collected_at, created_at, finished_at)"
            + " VALUES (?, 'BID', 'R26BK001', ?, '질문', 'DONE', ?, FALSE,"
            + " CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
        memberId,
        task,
        answerJson);
    return jdbc.queryForObject("SELECT MAX(id) FROM ai_question", Long.class);
  }

  private String bearer() {
    return "Bearer " + accessTokenProvider.issue(1, 10, "OWNER").token();
  }

  // 8
  @Test
  void 끝난_QUALIFICATION_질문을_조회하면_items와_근거_안내가_나오고_answer_sections는_null이다() throws Exception {
    // Given
    long id = insertDone(1, "QUALIFICATION", QUALIFICATION_JSON);

    // When / Then
    mockMvc
        .perform(get("/api/ai/questions/" + id).header("Authorization", bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.task").value("QUALIFICATION"))
        .andExpect(jsonPath("$.data.items[0].name").value("직접생산 확인"))
        .andExpect(jsonPath("$.data.items[0].requirement").value("직접생산확인증명서 보유"))
        .andExpect(jsonPath("$.data.items[0].companyValue").value("직접생산 예"))
        .andExpect(jsonPath("$.data.items[0].status").value("MET"))
        .andExpect(jsonPath("$.data.items[0].citations[0]").value(1))
        .andExpect(jsonPath("$.data.citations[0].n").value(1))
        .andExpect(jsonPath("$.data.notice").value("참고용 안내"))
        .andExpect(jsonPath("$.data.docNotice").value(nullValue()))
        .andExpect(jsonPath("$.data.canceled").value(false))
        .andExpect(jsonPath("$.data.collectedAt").exists())
        .andExpect(jsonPath("$.data.answer").value(nullValue()))
        .andExpect(jsonPath("$.data.sections").value(nullValue()));
  }

  // 9 회귀 보호
  @Test
  void 남의_QUALIFICATION_질문을_조회하면_404다() throws Exception {
    // Given 회원 2의 질문
    long id = insertDone(2, "QUALIFICATION", QUALIFICATION_JSON);

    // When / Then
    mockMvc
        .perform(get("/api/ai/questions/" + id).header("Authorization", bearer()))
        .andExpect(status().isNotFound());
  }

  // 10
  @Test
  void 끝난_CHAT_질문을_조회하면_items_키가_null로_있고_나머지는_그대로다() throws Exception {
    // Given
    long id = insertDone(1, "CHAT", ANSWER_JSON);

    // When / Then
    mockMvc
        .perform(get("/api/ai/questions/" + id).header("Authorization", bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data").value(hasKey("items")))
        .andExpect(jsonPath("$.data.items").value(nullValue()))
        .andExpect(jsonPath("$.data.task").value("CHAT"))
        .andExpect(jsonPath("$.data.answer").value("마감은 12월 10일이에요"))
        .andExpect(jsonPath("$.data.sections").value(nullValue()));
  }
}
