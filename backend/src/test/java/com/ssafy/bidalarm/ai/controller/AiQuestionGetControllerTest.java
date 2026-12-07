package com.ssafy.bidalarm.ai.controller;

import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** FR-AI-01.9 GET /api/ai/questions/{questionId} 응답 모양과 연결. 규칙은 AiQuestionGetServiceTest. */
@SpringBootTest
@AutoConfigureMockMvc
class AiQuestionGetControllerTest {

  private static final String ANSWER_JSON =
      "{\"answer\":\"입찰 마감은 12월 10일이에요\","
          + "\"citations\":[{\"n\":1,\"title\":\"공고문\",\"location\":\"3쪽\","
          + "\"url\":\"https://example.test/doc.hwp\"}],"
          + "\"notice\":null,\"docNotice\":\"문서에 없는 내용은 답하지 않았어요\"}";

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

  private String bearer() {
    return "Bearer " + accessTokenProvider.issue(1, 10, "OWNER").token();
  }

  // 1
  @Test
  void 끝난_질문을_조회하면_200과_답_칸과_KST_시각이_나온다() throws Exception {
    // Given 방금(시계 주입 없이 지금 기준 1시간 전) 만든 DONE 질문
    jdbc.update(
        "INSERT INTO ai_question (member_id, target_type, target_no, question, status, answer_json,"
            + " canceled, collected_at, created_at, finished_at)"
            + " VALUES (1, 'BID', 'R26BK001', '마감이 언제예요?', 'DONE', ?, FALSE,"
            + " CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
        ANSWER_JSON);
    long id = jdbc.queryForObject("SELECT MAX(id) FROM ai_question", Long.class);

    // When / Then
    mockMvc
        .perform(get("/api/ai/questions/" + id).header("Authorization", bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.questionId").value(id))
        .andExpect(jsonPath("$.data.status").value("DONE"))
        .andExpect(jsonPath("$.data.answer").value("입찰 마감은 12월 10일이에요"))
        .andExpect(jsonPath("$.data.citations[0].n").value(1))
        .andExpect(jsonPath("$.data.canceled").value(false))
        .andExpect(jsonPath("$.data.collectedAt").value(endsWith("+09:00")))
        .andExpect(jsonPath("$.data.createdAt").value(endsWith("+09:00")))
        .andExpect(jsonPath("$.data.answeredAt").value(endsWith("+09:00")))
        .andExpect(jsonPath("$.error").doesNotExist());
  }

  // 5
  @Test
  void Access_없이_조회하면_401이다() throws Exception {
    // Given Authorization 헤더 없음

    // When / Then
    mockMvc
        .perform(get("/api/ai/questions/1"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 8
  @ParameterizedTest
  @ValueSource(strings = {"abc", "99999999999999999999"})
  void 번호가_숫자가_아니거나_Long을_넘으면_400이다(String path) throws Exception {
    // Given 로그인한 회원

    // When / Then
    mockMvc
        .perform(get("/api/ai/questions/" + path).header("Authorization", bearer()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
  }
}
