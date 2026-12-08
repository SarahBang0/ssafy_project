package com.ssafy.bidalarm.bid.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.bidalarm.global.auth.AccessTokenProvider;
import java.net.URI;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * FR-BID-06.7 POST /api/bids/{bidNo}/qualification/explain. H2 + MockMvc + 고정 시계(KST 2026-12-08
 * 10:00).
 */
@SpringBootTest
@AutoConfigureMockMvc
class BidQualificationExplainControllerTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final String NO = "R26BK01773383";
  private static final String URL = "/api/bids/" + NO + "/qualification/explain";
  private static final String QUESTION = "이 공고의 참가 자격을 우리 회사 정보와 비교해 근거와 함께 설명해 줘.";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-08T01:00:00Z"), KST);
    }
  }

  @Autowired MockMvc mockMvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired AccessTokenProvider accessTokenProvider;
  @Autowired PasswordEncoder passwordEncoder;

  @BeforeEach
  void setUp() {
    clean();
    // 회사 10: 지역·면허·규모가 모두 빈 회사
    jdbc.update("INSERT INTO company (id, name, business_no) VALUES (10, '가나다건설', '1234567890')");
    insertMember(1, "kim@a.com", "OWNER", "ACTIVE");
    insertMember(2, "lee@a.com", "MEMBER", "ACTIVE");
    insertMember(3, "gone@a.com", "OWNER", "INACTIVE");
    jdbc.update("INSERT INTO bid (bid_no) VALUES (?)", NO);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, notice_kind, title, registered_at,"
            + " raw_json, collected_at) VALUES (?, '000', 'ACTIVE', '일반공고', '제목',"
            + " '2026-12-07 09:00:00', '{}', '2026-12-07 10:00:00')",
        NO);
  }

  @AfterEach
  void tearDown() {
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM ai_question");
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertMember(long id, String email, String role, String status) {
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (?, 10, ?, ?, ?, ?, ?)",
        id,
        email,
        passwordEncoder.encode("abcd1234"),
        "이름" + id,
        role,
        status);
  }

  private long insertQuestion(long memberId, String task, String status) {
    jdbc.update(
        "INSERT INTO ai_question (member_id, target_type, target_no, task, question, status,"
            + " created_at) VALUES (?, 'BID', ?, ?, '질문', ?, '2026-12-08 09:00:00')",
        memberId,
        NO,
        task,
        status);
    return jdbc.queryForObject(
        "SELECT MAX(id) FROM ai_question WHERE member_id = ?", Long.class, memberId);
  }

  private String bearer(long memberId, String role) {
    return "Bearer " + accessTokenProvider.issue(memberId, 10, role).token();
  }

  private ResultActions explain(String url, long memberId, String role) throws Exception {
    return mockMvc.perform(post(url).header("Authorization", bearer(memberId, role)));
  }

  private int rowCount() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM ai_question", Integer.class);
  }

  // 1
  @Test
  void 프로필이_빈_회사의_대표가_접수하면_202와_QUALIFICATION_질문_행이_생긴다() throws Exception {
    // When
    ResultActions result = explain(URL, 1, "OWNER");

    // Then
    result
        .andExpect(status().isAccepted())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.data.questionId").isNumber())
        .andExpect(jsonPath("$.data.status").value("PENDING"));
    List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM ai_question");
    assertThat(rows).hasSize(1);
    Map<String, Object> row = rows.get(0);
    assertThat(row.get("TASK")).isEqualTo("QUALIFICATION");
    assertThat(row.get("TARGET_TYPE")).isEqualTo("BID");
    assertThat(row.get("TARGET_NO")).isEqualTo(NO);
    assertThat(row.get("QUESTION")).isEqualTo(QUESTION);
    assertThat(row.get("STATUS")).isEqualTo("PENDING");
    assertThat(((Timestamp) row.get("CREATED_AT")).toLocalDateTime())
        .isEqualTo(LocalDateTime.of(2026, 12, 8, 10, 0, 0));
  }

  // 2
  @Test
  void 공백과_소문자가_섞인_공고번호도_정리해서_DB_번호로_접수한다() throws Exception {
    // When
    ResultActions result =
        mockMvc.perform(
            post(URI.create("/api/bids/%20r26bk01773383%20/qualification/explain"))
                .header("Authorization", bearer(1, "OWNER")));

    // Then
    result.andExpect(status().isAccepted());
    assertThat(jdbc.queryForObject("SELECT target_no FROM ai_question", String.class))
        .isEqualTo(NO);
  }

  // 3-1 (회귀 보호)
  @Test
  void 토큰이_없으면_401_UNAUTHORIZED이고_행이_없다() throws Exception {
    // When / Then
    mockMvc
        .perform(post(URL))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    assertThat(rowCount()).isZero();
  }

  // 3-2
  @Test
  void 탈퇴_회원의_토큰이면_401_UNAUTHORIZED이고_행이_없다() throws Exception {
    // When / Then
    explain(URL, 3, "OWNER")
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    assertThat(rowCount()).isZero();
  }

  // 4-1
  @Test
  void 공고번호가_공백만이면_400_INVALID_INPUT이고_행이_없다() throws Exception {
    // When / Then
    mockMvc
        .perform(
            post(URI.create("/api/bids/%20/qualification/explain"))
                .header("Authorization", bearer(1, "OWNER")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertThat(rowCount()).isZero();
  }

  // 4-2
  @Test
  void 공고번호가_21자면_400_INVALID_INPUT이고_행이_없다() throws Exception {
    // When / Then
    explain("/api/bids/" + "A".repeat(21) + "/qualification/explain", 1, "OWNER")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    assertThat(rowCount()).isZero();
  }

  // 5
  @Test
  void 없는_공고번호면_404_BID_NOT_FOUND이고_행이_없다() throws Exception {
    // When / Then
    explain("/api/bids/NOSUCH0000001/qualification/explain", 1, "OWNER")
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("BID_NOT_FOUND"));
    assertThat(rowCount()).isZero();
  }

  // 6-1
  @Test
  void 내_PENDING_질문이_있으면_429와_그_questionId를_주고_행이_늘지_않는다() throws Exception {
    // Given CHAT 질문이 PENDING
    long id = insertQuestion(1, "CHAT", "PENDING");

    // When / Then
    explain(URL, 1, "OWNER")
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.error.code").value("AI_QUESTION_IN_PROGRESS"))
        .andExpect(jsonPath("$.error.details.questionId").value(id));
    assertThat(rowCount()).isEqualTo(1);
  }

  // 6-2
  @Test
  void 내_RUNNING_질문이_있으면_429와_그_questionId를_주고_행이_늘지_않는다() throws Exception {
    // Given
    long id = insertQuestion(1, "CHAT", "RUNNING");

    // When / Then
    explain(URL, 1, "OWNER")
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.error.code").value("AI_QUESTION_IN_PROGRESS"))
        .andExpect(jsonPath("$.error.details.questionId").value(id));
    assertThat(rowCount()).isEqualTo(1);
  }

  // 7-1
  @Test
  void 다른_회원만_PENDING_질문이_있으면_내_접수는_202다() throws Exception {
    // Given
    insertQuestion(2, "CHAT", "PENDING");

    // When / Then
    explain(URL, 1, "OWNER").andExpect(status().isAccepted());
    assertThat(rowCount()).isEqualTo(2);
  }

  // 7-2
  @Test
  void 내_질문이_DONE_FAILED뿐이면_202다() throws Exception {
    // Given
    insertQuestion(1, "CHAT", "DONE");
    insertQuestion(1, "CHAT", "FAILED");

    // When / Then
    explain(URL, 1, "OWNER").andExpect(status().isAccepted());
    assertThat(rowCount()).isEqualTo(3);
  }

  // 8-1
  @Test
  void 탈퇴_회원이_없는_번호로_부르면_404가_아니라_401이다() throws Exception {
    // When / Then
    explain("/api/bids/NOSUCH0000001/qualification/explain", 3, "OWNER")
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
  }

  // 8-2
  @Test
  void 없는_번호와_진행_중_질문이_함께면_429가_아니라_404다() throws Exception {
    // Given
    insertQuestion(1, "CHAT", "PENDING");

    // When / Then
    explain("/api/bids/NOSUCH0000001/qualification/explain", 1, "OWNER")
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error.code").value("BID_NOT_FOUND"));
  }

  // 9
  @Test
  void ai_question_task에_QUALIFICATION_행을_직접_넣을_수_있다() {
    // When
    long id = insertQuestion(1, "QUALIFICATION", "PENDING");

    // Then
    assertThat(jdbc.queryForObject("SELECT task FROM ai_question WHERE id = ?", String.class, id))
        .isEqualTo("QUALIFICATION");
  }
}
