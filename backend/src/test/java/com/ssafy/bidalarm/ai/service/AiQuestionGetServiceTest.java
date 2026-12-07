package com.ssafy.bidalarm.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.bidalarm.ai.client.AiCitation;
import com.ssafy.bidalarm.ai.dto.AiQuestionDetail;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-AI-01.9 결과 조회 규칙. H2 + 고정 시계(KST 2026-12-07 10:00). */
@SpringBootTest
class AiQuestionGetServiceTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final AuthMember ACTIVE = new AuthMember(1, 10, "OWNER");
  private static final AuthMember WITHDRAWN = new AuthMember(4, 10, "OWNER");

  private static final String ANSWER_JSON =
      "{\"answer\":\"입찰 마감은 12월 10일이에요\","
          + "\"citations\":[{\"n\":1,\"title\":\"공고문\",\"location\":\"3쪽\","
          + "\"url\":\"https://example.test/doc.hwp\"}],"
          + "\"notice\":null,\"docNotice\":\"문서에 없는 내용은 답하지 않았어요\"}";

  @TestConfiguration
  static class TestBeans {
    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2026-12-07T01:00:00Z"), KST);
    }
  }

  @Autowired AiQuestionService service;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'owner@member.test', 'x', '홍길동', 'OWNER', 'ACTIVE')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (2, 10, 'other@member.test', 'x', '김다른', 'OWNER', 'ACTIVE')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (4, 10, 'gone@member.test', 'x', '김탈퇴', 'OWNER', 'INACTIVE')");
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

  private long insert(
      long memberId,
      String targetType,
      String status,
      String answerJson,
      String errorCode,
      Boolean canceled,
      String collectedAt,
      String createdAt,
      String finishedAt) {
    jdbc.update(
        "INSERT INTO ai_question (member_id, target_type, target_no, question, status, answer_json,"
            + " error_code, canceled, collected_at, created_at, finished_at)"
            + " VALUES (?, ?, 'R26BK001', '마감이 언제예요?', ?, ?, ?, ?, ?, ?, ?)",
        memberId,
        targetType,
        status,
        answerJson,
        errorCode,
        canceled,
        collectedAt,
        createdAt,
        finishedAt);
    return jdbc.queryForObject("SELECT MAX(id) FROM ai_question", Long.class);
  }

  private long insertAt(String createdAt) {
    return insert(1, "BID", "PENDING", null, null, null, null, createdAt, null);
  }

  private void expectError(AuthMember member, long id, ErrorCode code) {
    assertThatThrownBy(() -> service.get(member, id))
        .isInstanceOfSatisfying(
            BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(code));
  }

  private void assertAnswerSideNull(AiQuestionDetail d) {
    assertThat(d.answer()).isNull();
    assertThat(d.citations()).isNull();
    assertThat(d.notice()).isNull();
    assertThat(d.docNotice()).isNull();
    assertThat(d.canceled()).isNull();
    assertThat(d.collectedAt()).isNull();
    assertThat(d.answeredAt()).isNull();
  }

  // 1
  @Test
  void 내_공고_질문이_DONE이면_15칸이_모두_채워져_나온다() {
    // Given DONE, answer_json 4칸, canceled false
    long id =
        insert(
            1,
            "BID",
            "DONE",
            ANSWER_JSON,
            null,
            false,
            "2026-12-07 08:00:00",
            "2026-12-07 09:00:00",
            "2026-12-07 09:00:20");

    // When
    AiQuestionDetail d = service.get(ACTIVE, id);

    // Then
    assertThat(d.questionId()).isEqualTo(id);
    assertThat(d.targetType()).isEqualTo("BID");
    assertThat(d.targetNo()).isEqualTo("R26BK001");
    assertThat(d.question()).isEqualTo("마감이 언제예요?");
    assertThat(d.status()).isEqualTo("DONE");
    assertThat(d.answer()).isEqualTo("입찰 마감은 12월 10일이에요");
    assertThat(d.citations())
        .containsExactly(new AiCitation(1, "공고문", "3쪽", "https://example.test/doc.hwp"));
    assertThat(d.notice()).isNull();
    assertThat(d.docNotice()).isEqualTo("문서에 없는 내용은 답하지 않았어요");
    assertThat(d.canceled()).isFalse();
    assertThat(d.errorCode()).isNull();
    assertThat(d.errorMessage()).isNull();
    assertThat(d.collectedAt()).isEqualTo(LocalDateTime.of(2026, 12, 7, 8, 0, 0));
    assertThat(d.createdAt()).isEqualTo(LocalDateTime.of(2026, 12, 7, 9, 0, 0));
    assertThat(d.answeredAt()).isEqualTo(LocalDateTime.of(2026, 12, 7, 9, 0, 20));
  }

  // 2
  @ParameterizedTest
  @ValueSource(strings = {"PENDING", "RUNNING"})
  void 답을_기다리는_질문은_답_쪽_칸과_오류_칸이_모두_null이다(String status) {
    // Given PENDING 또는 RUNNING
    long id = insert(1, "BID", status, null, null, null, null, "2026-12-07 09:00:00", null);

    // When
    AiQuestionDetail d = service.get(ACTIVE, id);

    // Then
    assertAnswerSideNull(d);
    assertThat(d.errorCode()).isNull();
    assertThat(d.errorMessage()).isNull();
    assertThat(d.question()).isEqualTo("마감이 언제예요?");
    assertThat(d.status()).isEqualTo(status);
    assertThat(d.createdAt()).isEqualTo(LocalDateTime.of(2026, 12, 7, 9, 0, 0));
  }

  // 3
  @ParameterizedTest
  @CsvSource({
    "AI_TIMEOUT,답을 만드는 데 너무 오래 걸렸어요. 다시 물어봐 주세요",
    "AI_UNAVAILABLE,지금 AI를 쓸 수 없어요. 잠시 뒤 다시 물어봐 주세요",
    "AI_FAILED,답을 만들지 못했어요. 다시 물어봐 주세요",
    "TARGET_NOT_FOUND,공고나 사전규격을 찾을 수 없어요",
    "SERVER_RESTARTED,서버가 다시 켜져 답을 만들지 못했어요. 다시 물어봐 주세요"
  })
  void 실패한_질문은_오류_코드와_정해진_문구를_주고_답_쪽_칸은_null이다(String code, String message) {
    // Given FAILED + error_code
    long id =
        insert(
            1,
            "BID",
            "FAILED",
            null,
            code,
            null,
            null,
            "2026-12-07 09:00:00",
            "2026-12-07 09:02:00");

    // When
    AiQuestionDetail d = service.get(ACTIVE, id);

    // Then
    assertThat(d.status()).isEqualTo("FAILED");
    assertThat(d.errorCode()).isEqualTo(code);
    assertThat(d.errorMessage()).isEqualTo(message);
    assertAnswerSideNull(d);
  }

  // 4
  @Test
  void 사전규격_질문이_DONE이면_canceled가_null이다() {
    // Given 사전규격 질문 DONE, canceled 칸 NULL
    long id =
        insert(
            1,
            "PRE_SPEC",
            "DONE",
            ANSWER_JSON,
            null,
            null,
            "2026-12-07 08:00:00",
            "2026-12-07 09:00:00",
            "2026-12-07 09:00:20");

    // When
    AiQuestionDetail d = service.get(ACTIVE, id);

    // Then
    assertThat(d.targetType()).isEqualTo("PRE_SPEC");
    assertThat(d.canceled()).isNull();
  }

  // 5
  @Test
  void 탈퇴한_회원의_남은_Access로_조회하면_401이다() {
    // Given 탈퇴(INACTIVE) 회원 4, 질문은 있는 번호
    long id = insertAt("2026-12-07 09:00:00");

    // When / Then
    expectError(WITHDRAWN, id, ErrorCode.UNAUTHORIZED);
  }

  // 6
  @Test
  void 남의_질문을_조회하면_404_AI_QUESTION_NOT_FOUND다() {
    // Given 회원 2의 질문
    long id = insert(2, "BID", "PENDING", null, null, null, null, "2026-12-07 09:00:00", null);

    // When / Then 회원 1이 조회
    expectError(ACTIVE, id, ErrorCode.AI_QUESTION_NOT_FOUND);
  }

  // 6
  @ParameterizedTest
  @ValueSource(longs = {999999L, 0L, -1L})
  void 없는_번호나_0이나_음수를_조회하면_404_AI_QUESTION_NOT_FOUND다(long id) {
    // Given 그 번호의 행 없음

    // When / Then
    expectError(ACTIVE, id, ErrorCode.AI_QUESTION_NOT_FOUND);
  }

  // 7
  @Test
  void 만든_지_167시간_59분이면_조회된다() {
    // Given created_at = 지금 - 167h59m
    long id = insertAt("2026-11-30 10:01:00");

    // When
    AiQuestionDetail d = service.get(ACTIVE, id);

    // Then
    assertThat(d.questionId()).isEqualTo(id);
  }

  // 7
  @Test
  void 만든_지_정확히_168시간이면_404다() {
    // Given created_at = 지금 - 168h
    long id = insertAt("2026-11-30 10:00:00");

    // When / Then 행이 남아 있어도 시간으로 판정
    expectError(ACTIVE, id, ErrorCode.AI_QUESTION_NOT_FOUND);
  }

  // 7
  @Test
  void 만든_지_168시간_1분이면_404다() {
    // Given created_at = 지금 - 168h1m
    long id = insertAt("2026-11-30 09:59:00");

    // When / Then
    expectError(ACTIVE, id, ErrorCode.AI_QUESTION_NOT_FOUND);
  }
}
