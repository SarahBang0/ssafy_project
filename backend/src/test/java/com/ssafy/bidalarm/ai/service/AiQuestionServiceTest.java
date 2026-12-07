package com.ssafy.bidalarm.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.bidalarm.ai.dto.AiQuestionCreated;
import com.ssafy.bidalarm.ai.dto.AiQuestionRequest;
import com.ssafy.bidalarm.global.auth.AuthMember;
import com.ssafy.bidalarm.global.exception.BusinessException;
import com.ssafy.bidalarm.global.exception.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

/** FR-AI-01.7 질문 접수 규칙. 입력 검사·확인 순서·429·저장 값은 여기서만 본다(D-70). H2 + 고정 시계(KST 2026-12-07 10:00). */
@SpringBootTest
class AiQuestionServiceTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final AuthMember ACTIVE = new AuthMember(1, 10, "OWNER");
  private static final AuthMember WITHDRAWN = new AuthMember(4, 10, "OWNER");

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
            + " VALUES (4, 10, 'gone@member.test', 'x', '김탈퇴', 'OWNER', 'INACTIVE')");
    jdbc.update("INSERT INTO bid (bid_no) VALUES ('R26BK001')");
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
    jdbc.update("DELETE FROM bid");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private AiQuestionRequest bid(String question) {
    return new AiQuestionRequest("BID", "R26BK001", question);
  }

  private int rowCount() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM ai_question", Integer.class);
  }

  private long insertQuestion(long memberId, String status) {
    jdbc.update(
        "INSERT INTO ai_question (member_id, target_type, target_no, question, status, created_at)"
            + " VALUES (?, 'BID', 'R26BK001', '앞선 질문', ?, '2026-12-07 09:00:00')",
        memberId,
        status);
    return jdbc.queryForObject("SELECT MAX(id) FROM ai_question", Long.class);
  }

  private void expectError(AuthMember member, AiQuestionRequest request, ErrorCode code) {
    assertThatThrownBy(() -> service.create(member, request))
        .isInstanceOfSatisfying(
            BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(code));
  }

  // 1
  @Test
  void 로그인_회원이_공고에_질문하면_앞뒤_공백을_뺀_질문으로_PENDING_행이_만들어진다() {
    // Given 공고 R26BK001이 있다 (setUp)

    // When
    AiQuestionCreated created = service.create(ACTIVE, bid("  질문  "));

    // Then
    assertThat(created.status()).isEqualTo("PENDING");
    Map<String, Object> row =
        jdbc.queryForMap("SELECT * FROM ai_question WHERE id = " + created.questionId());
    assertThat(row.get("member_id")).isEqualTo(1L);
    assertThat(row.get("target_type")).isEqualTo("BID");
    assertThat(row.get("target_no")).isEqualTo("R26BK001");
    assertThat(row.get("question")).isEqualTo("질문");
    assertThat(row.get("status")).isEqualTo("PENDING");
    assertThat(row.get("answer_json")).isNull();
    assertThat(row.get("error_code")).isNull();
    assertThat(row.get("canceled")).isNull();
    assertThat(row.get("collected_at")).isNull();
    assertThat(row.get("started_at")).isNull();
    assertThat(row.get("finished_at")).isNull();
  }

  // 1
  @Test
  void 접수한_행의_created_at은_주입한_시계의_KST_시각이다() {
    // Given 고정 시계 2026-12-07 10:00 KST

    // When
    AiQuestionCreated created = service.create(ACTIVE, bid("질문"));

    // Then
    LocalDateTime createdAt =
        jdbc.query(
            "SELECT created_at FROM ai_question WHERE id = " + created.questionId(),
            rs -> {
              rs.next();
              return rs.getObject(1, LocalDateTime.class);
            });
    assertThat(createdAt).isEqualTo(LocalDateTime.of(2026, 12, 7, 10, 0));
  }

  // 2
  @Test
  void 사전규격에_질문하면_target_type이_PRE_SPEC인_행이_만들어진다() {
    // Given 사전규격 R26BD001이 있다 (setUp)

    // When
    AiQuestionCreated created =
        service.create(ACTIVE, new AiQuestionRequest("PRE_SPEC", "R26BD001", "질문"));

    // Then
    assertThat(created.status()).isEqualTo("PENDING");
    assertThat(
            jdbc.queryForObject(
                "SELECT target_type FROM ai_question WHERE id = " + created.questionId(),
                String.class))
        .isEqualTo("PRE_SPEC");
  }

  // 3
  @Test
  void 탈퇴한_회원의_남은_Access로_질문하면_401이고_행이_없다() {
    // Given 탈퇴(INACTIVE) 회원 4

    // When / Then
    expectError(WITHDRAWN, bid("질문"), ErrorCode.UNAUTHORIZED);
    assertThat(rowCount()).isZero();
  }

  // 4
  @Test
  void 질문이_코드포인트_500자면_접수되고_그대로_저장된다() {
    // Given 「가」 499개 + 「😀」 1개 = 코드포인트 500
    String question = "가".repeat(499) + "😀";

    // When
    AiQuestionCreated created = service.create(ACTIVE, bid(question));

    // Then
    assertThat(
            jdbc.queryForObject(
                "SELECT question FROM ai_question WHERE id = " + created.questionId(),
                String.class))
        .isEqualTo(question);
  }

  // 5
  @Test
  void 질문이_501자면_400_INVALID_INPUT이고_행이_없다() {
    // Given 「가」 501개

    // When / Then
    expectError(ACTIVE, bid("가".repeat(501)), ErrorCode.INVALID_INPUT);
    assertThat(rowCount()).isZero();
  }

  // 5
  @Test
  void 질문이_공백뿐이면_400_INVALID_INPUT이고_행이_없다() {
    // Given 공백 세 칸

    // When / Then
    expectError(ACTIVE, bid("   "), ErrorCode.INVALID_INPUT);
    assertThat(rowCount()).isZero();
  }

  // 6
  @ParameterizedTest
  @MethodSource("badTargets")
  void 대상_종류나_번호가_틀리면_400_INVALID_INPUT이고_행이_없다(String type, String no) {
    // Given 소문자 종류·종류 없음·41자 번호·빈 번호

    // When / Then
    expectError(ACTIVE, new AiQuestionRequest(type, no, "질문"), ErrorCode.INVALID_INPUT);
    assertThat(rowCount()).isZero();
  }

  static Stream<Arguments> badTargets() {
    return Stream.of(
        Arguments.of("bid", "R26BK001"),
        Arguments.of(null, "R26BK001"),
        Arguments.of("BID", "R".repeat(41)),
        Arguments.of("BID", ""));
  }

  // 6
  @Test
  void 번호가_40자인_없는_공고는_입력_검사를_지나_404_BID_NOT_FOUND이다() {
    // Given 40자 번호인 공고는 없다

    // When / Then
    expectError(
        ACTIVE, new AiQuestionRequest("BID", "R".repeat(40), "질문"), ErrorCode.BID_NOT_FOUND);
  }

  // 7
  @Test
  void 없는_공고_번호는_404_BID_NOT_FOUND이다() {
    // Given 공고 R26BK999는 없다

    // When / Then
    expectError(ACTIVE, new AiQuestionRequest("BID", "R26BK999", "질문"), ErrorCode.BID_NOT_FOUND);
    assertThat(rowCount()).isZero();
  }

  // 7
  @Test
  void 없는_사전규격_번호는_404_PRE_SPEC_NOT_FOUND이다() {
    // Given 사전규격 R26BD999는 없다

    // When / Then
    expectError(
        ACTIVE, new AiQuestionRequest("PRE_SPEC", "R26BD999", "질문"), ErrorCode.PRE_SPEC_NOT_FOUND);
    assertThat(rowCount()).isZero();
  }

  // 8
  @Test
  void 탈퇴한_회원이_틀린_입력을_보내도_401이_먼저다() {
    // Given 탈퇴 회원 + 공백뿐인 질문

    // When / Then
    expectError(WITHDRAWN, bid("   "), ErrorCode.UNAUTHORIZED);
  }

  // 8
  @Test
  void 틀린_입력과_없는_대상이_함께면_400이_404보다_먼저다() {
    // Given 공백뿐인 질문 + 없는 공고

    // When / Then
    expectError(ACTIVE, new AiQuestionRequest("BID", "R26BK999", "   "), ErrorCode.INVALID_INPUT);
  }

  // 8
  @Test
  void 없는_대상과_대기_질문이_함께면_404가_429보다_먼저다() {
    // Given 그 회원의 PENDING 질문 + 없는 공고
    insertQuestion(1, "PENDING");

    // When / Then
    expectError(ACTIVE, new AiQuestionRequest("BID", "R26BK999", "질문"), ErrorCode.BID_NOT_FOUND);
  }

  // 9
  @ParameterizedTest
  @MethodSource("inProgressStatuses")
  void 대기_중_질문이_있으면_429이고_그_질문_번호를_주며_행을_만들지_않는다(String status) {
    // Given 그 회원의 PENDING 또는 RUNNING 질문
    long existingId = insertQuestion(1, status);

    // When / Then
    assertThatThrownBy(() -> service.create(ACTIVE, bid("새 질문")))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> {
              assertThat(e.getErrorCode()).isEqualTo(ErrorCode.AI_QUESTION_IN_PROGRESS);
              assertThat(e.getDetails()).containsEntry("questionId", existingId);
            });
    assertThat(rowCount()).isEqualTo(1);
  }

  static Stream<String> inProgressStatuses() {
    return Stream.of("PENDING", "RUNNING");
  }

  // 9
  @Test
  void 끝난_질문_DONE과_FAILED뿐이면_새_질문이_접수된다() {
    // Given 그 회원의 DONE·FAILED 질문만 있다
    insertQuestion(1, "DONE");
    insertQuestion(1, "FAILED");

    // When
    AiQuestionCreated created = service.create(ACTIVE, bid("새 질문"));

    // Then
    assertThat(created.status()).isEqualTo("PENDING");
    assertThat(rowCount()).isEqualTo(3);
  }
}
