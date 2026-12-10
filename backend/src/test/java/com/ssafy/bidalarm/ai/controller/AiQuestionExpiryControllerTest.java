package com.ssafy.bidalarm.ai.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.ai.worker.AiQuestionExpiry;
import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** FR-AI-01.20 만료 뒤 접수(429 → 202)와 조회. 시계를 손으로 움직이는 KST 시계 + H2. */
@SpringBootTest
@AutoConfigureMockMvc
class AiQuestionExpiryControllerTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String BODY =
      "{\"targetType\":\"BID\",\"targetNo\":\"R26BK001\",\"question\":\"질문\"}";

  /** 테스트가 시각을 바꿀 수 있는 시계. */
  static class MutableClock extends Clock {
    private volatile Instant now = Instant.parse("2026-12-10T01:00:00Z");

    void set(String instant) {
      now = Instant.parse(instant);
    }

    @Override
    public ZoneId getZone() {
      return KST;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return now;
    }
  }

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    MutableClock mutableClock() {
      return new MutableClock();
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;
  @Autowired MutableClock clock;
  @Autowired AiQuestionExpiry expiry;

  @BeforeEach
  void setUp() {
    clean();
    clock.set("2026-12-10T01:00:00Z");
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

  private long insert(String status, String createdAt) {
    jdbc.update(
        "INSERT INTO ai_question (member_id, target_type, target_no, question, status, created_at)"
            + " VALUES (1, 'BID', 'R26BK001', '앞선 질문', ?, ?)",
        status,
        createdAt);
    return jdbc.queryForObject("SELECT MAX(id) FROM ai_question", Long.class);
  }

  // 5
  @Test
  void 만료되기_전엔_429이고_만료된_뒤에는_새_질문이_202로_접수된다() throws Exception {
    // Given 지금(10:00:00) 기준 4:59 전에 접수한 PENDING
    insert("PENDING", "2026-12-10 09:55:01");
    mockMvc
        .perform(
            post("/api/ai/questions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(BODY)
                .header("Authorization", bearer()))
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.error.code").value("AI_QUESTION_IN_PROGRESS"));

    // When 시계가 1초 가 접수 5분이 되고 만료가 돈다
    clock.set("2026-12-10T01:00:01Z");
    expiry.expire();

    // Then 다시 물으면 접수된다
    mockMvc
        .perform(
            post("/api/ai/questions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(BODY)
                .header("Authorization", bearer()))
        .andExpect(status().isAccepted())
        .andExpect(jsonPath("$.data.status").value("PENDING"));
  }

  // 7
  @Test
  void 만료된_내_질문을_조회하면_FAILED_AI_TIMEOUT과_정해진_문구가_나온다() throws Exception {
    // Given 6분 전 접수한 RUNNING 질문이 만료됐다
    long id = insert("RUNNING", "2026-12-10 09:54:00");
    expiry.expire();

    // When / Then
    mockMvc
        .perform(get("/api/ai/questions/" + id).header("Authorization", bearer()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("FAILED"))
        .andExpect(jsonPath("$.data.errorCode").value("AI_TIMEOUT"))
        .andExpect(jsonPath("$.data.errorMessage").value("답을 만드는 데 너무 오래 걸렸어요. 다시 물어봐 주세요"));
  }
}
