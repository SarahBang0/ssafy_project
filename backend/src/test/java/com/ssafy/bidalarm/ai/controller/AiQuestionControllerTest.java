package com.ssafy.bidalarm.ai.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** FR-AI-01.7 POST /api/ai/questions 응답 모양과 연결. 규칙은 AiQuestionServiceTest에서 본다(D-70). */
@SpringBootTest
@AutoConfigureMockMvc
class AiQuestionControllerTest {

  private static final String BODY =
      "{\"targetType\":\"BID\",\"targetNo\":\"R26BK001\",\"question\":\"질문\"}";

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

  // 1
  @Test
  void 질문을_접수하면_202와_질문_번호와_PENDING_상태를_준다() throws Exception {
    // Given 로그인한 회원과 있는 공고

    // When / Then
    mockMvc
        .perform(
            post("/api/ai/questions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(BODY)
                .header(
                    "Authorization", "Bearer " + accessTokenProvider.issue(1, 10, "OWNER").token()))
        .andExpect(status().isAccepted())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.questionId").isNumber())
        .andExpect(jsonPath("$.data.status").value("PENDING"))
        .andExpect(jsonPath("$.error").doesNotExist());
  }

  // 3
  @Test
  void Access_없이_질문하면_401이고_행이_없다() throws Exception {
    // Given Authorization 헤더 없음

    // When / Then
    mockMvc
        .perform(post("/api/ai/questions").contentType(MediaType.APPLICATION_JSON).content(BODY))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    org.assertj.core.api.Assertions.assertThat(
            jdbc.queryForObject("SELECT COUNT(*) FROM ai_question", Integer.class))
        .isZero();
  }
}
