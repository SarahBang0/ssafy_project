package com.ssafy.bidalarm.ai.worker;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.ai.client.AiAnswer;
import com.ssafy.bidalarm.ai.client.AiCallException;
import com.ssafy.bidalarm.ai.client.AiChecklist;
import com.ssafy.bidalarm.ai.client.AiCitation;
import com.ssafy.bidalarm.ai.client.AiClient;
import com.ssafy.bidalarm.ai.client.AiClientProperties;
import com.ssafy.bidalarm.ai.client.AiErrorCode;
import com.ssafy.bidalarm.ai.client.AiQualification;
import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import com.ssafy.bidalarm.bid.dto.BidQualificationResponse;
import com.ssafy.bidalarm.bid.service.BidQualificationService;
import com.ssafy.bidalarm.company.service.CompanyProfileService;
import com.ssafy.bidalarm.prespec.mapper.PreSpecChecklistMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;

/**
 * FR-BID-06.8 작업자의 자격 설명(QUALIFICATION) 처리·저장. 가짜 AiClient + 고정 시계(KST 2026-12-07 10:00) + H2. 케이스
 * 3~7.
 */
@SpringBootTest
class AiQuestionQualificationWorkerTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final Duration WAIT = Duration.ofSeconds(5);
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 7, 10, 0);
  private static final LocalDateTime NOTICE_COLLECTED_AT = LocalDateTime.of(2026, 12, 5, 9, 0);
  private static final String NO = "R26BK001";

  private static final AiQualification RESULT =
      new AiQualification(
          List.of(
              new AiQualification.Item("직접생산 확인", "직접생산확인증명서 보유", "직접생산 예", "MET", List.of(1)),
              new AiQualification.Item("기업 규모", "중소기업", "중소기업", "MET", List.of())),
          List.of(new AiCitation(1, "공고문.pdf", "2쪽", "https://example.test/a.pdf")),
          "참고용 안내",
          null);

  /** qualification·ask·checklist를 호출 수와 함께 흉내 내는 가짜 AI 클라이언트. */
  static class FakeAiClient extends AiClient {
    final AtomicInteger qualificationCalls = new AtomicInteger();
    final AtomicInteger askCalls = new AtomicInteger();
    final AtomicInteger checklistCalls = new AtomicInteger();
    final AtomicReference<String> sentBidNo = new AtomicReference<>();
    final AtomicReference<Map<String, Object>> sentProfile = new AtomicReference<>();
    final AtomicReference<Map<String, Object>> sentJudgement = new AtomicReference<>();
    volatile RuntimeException qualificationError;

    FakeAiClient() {
      super(
          RestClient.builder(),
          new AiClientProperties(
              "http://localhost", "k", Duration.ofSeconds(1), Duration.ofSeconds(1)),
          new ObjectMapper());
    }

    @Override
    public AiQualification qualification(
        String bidNo, Map<String, Object> profile, Map<String, Object> serverJudgement) {
      qualificationCalls.incrementAndGet();
      sentBidNo.set(bidNo);
      sentProfile.set(profile);
      sentJudgement.set(serverJudgement);
      if (qualificationError != null) {
        throw qualificationError;
      }
      return RESULT;
    }

    @Override
    public AiAnswer ask(String targetType, String targetNo, String question) {
      askCalls.incrementAndGet();
      return new AiAnswer("답입니다", List.of(), null, null);
    }

    @Override
    public AiChecklist checklist(String preSpecNo) {
      checklistCalls.incrementAndGet();
      return new AiChecklist(
          List.of(new AiChecklist.Section("제출 서류", List.of("사업자등록증"))), List.of(), null, null);
    }
  }

  @Autowired AiQuestionMapper mapper;
  @Autowired PreSpecChecklistMapper checklistMapper;
  @Autowired CompanyProfileService profileService;
  @Autowired BidQualificationService qualificationService;
  @Autowired PlatformTransactionManager txManager;
  @Autowired JdbcTemplate jdbc;

  private final ObjectMapper json = new ObjectMapper();
  private ExecutorService executor;
  private FakeAiClient client;
  private AiQuestionWorker worker;

  @BeforeEach
  void setUp() {
    clean();
    // 회사 10: 빈 프로필(이름만)
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'owner@member.test', 'x', '홍길동', 'OWNER', 'ACTIVE')");
    jdbc.update(
        "INSERT INTO collect_log (job_type, range_start, range_end, status, started_at)"
            + " VALUES ('BID_LIMIT', '2026-12-07 00:00:00', '2026-12-07 12:00:00', 'SUCCESS',"
            + " '2026-12-07 12:00:00')");
    jdbc.update("INSERT INTO bid (bid_no) VALUES (?)", NO);
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, notice_kind, title, registered_at,"
            + " raw_json, collected_at) VALUES (?, '000', 'ACTIVE', '일반공고', '공고',"
            + " '2026-12-07 09:00:00', '{}', '2026-12-05 09:00:00')",
        NO);
    jdbc.update(
        "INSERT INTO bid_region_limit (bid_no, bid_ord, limit_no, region_name, collected_at)"
            + " VALUES (?, '000', 1, '부산광역시', '2026-12-07 10:00:00')",
        NO);
    executor = Executors.newCachedThreadPool();
    client = new FakeAiClient();
    Clock clock = Clock.fixed(Instant.parse("2026-12-07T01:00:00Z"), KST);
    worker =
        new AiQuestionWorker(
            client,
            mapper,
            clock,
            executor,
            checklistMapper,
            new TransactionTemplate(txManager),
            profileService,
            qualificationService);
  }

  @AfterEach
  void tearDown() {
    executor.shutdownNow();
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM ai_question");
    jdbc.update("DELETE FROM pre_spec_checklist");
    jdbc.update("DELETE FROM pre_spec");
    jdbc.update("DELETE FROM bid_region_limit");
    jdbc.update("DELETE FROM bid_license_limit");
    jdbc.update("DELETE FROM collect_log");
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    jdbc.update("DELETE FROM company_license");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void 회사_프로필을_채운다() {
    jdbc.update(
        "UPDATE company SET region = '부산광역시', industry = '소프트웨어 개발', scale = 'SME',"
            + " direct_production = TRUE, direct_production_items = '컴퓨터, 서버' WHERE id = 10");
    jdbc.update(
        "INSERT INTO company_license (company_id, license_code, license_name)"
            + " VALUES (10, '1468', '소프트웨어사업자')");
  }

  private long insertQuestion(String task, String type, String no) {
    jdbc.update(
        "INSERT INTO ai_question (member_id, target_type, target_no, task, question, status,"
            + " created_at) VALUES (1, ?, ?, ?, '질문', 'PENDING', '2026-12-07 09:59:00')",
        type,
        no,
        task);
    return jdbc.queryForObject("SELECT MAX(id) FROM ai_question", Long.class);
  }

  private long qualificationQuestion() {
    return insertQuestion("QUALIFICATION", "BID", NO);
  }

  private void runAndWait() {
    worker.runOnce();
    assertThat(worker.awaitIdle(WAIT)).as("작업자가 제때 끝남").isTrue();
  }

  private String text(long id, String column) {
    return jdbc.queryForObject(
        "SELECT " + column + " FROM ai_question WHERE id = ?", String.class, id);
  }

  private LocalDateTime time(long id, String column) {
    return jdbc.queryForObject(
        "SELECT " + column + " FROM ai_question WHERE id = ?", LocalDateTime.class, id);
  }

  // 3
  @Test
  void QUALIFICATION_질문은_qualification만_한_번_부르고_DONE이_된다() {
    // Given
    회사_프로필을_채운다();
    long id = qualificationQuestion();

    // When
    runAndWait();

    // Then
    assertThat(client.qualificationCalls.get()).isEqualTo(1);
    assertThat(client.askCalls.get()).isZero();
    assertThat(client.checklistCalls.get()).isZero();
    assertThat(client.sentBidNo.get()).isEqualTo(NO);
    assertThat(text(id, "status")).isEqualTo("DONE");
  }

  // 3
  @Test
  void 프로필은_여섯_칸_값_그대로_AI에_보낸다() {
    // Given
    회사_프로필을_채운다();
    qualificationQuestion();

    // When
    runAndWait();

    // Then
    JsonNode profile = json.valueToTree(client.sentProfile.get());
    assertThat(client.sentProfile.get())
        .containsOnlyKeys(
            "scale", "directProduction", "directProductionItems", "region", "licenses", "industry");
    assertThat(profile.get("scale").asText()).isEqualTo("SME");
    assertThat(profile.get("directProduction").asBoolean()).isTrue();
    assertThat(profile.get("directProductionItems").asText()).isEqualTo("컴퓨터, 서버");
    assertThat(profile.get("region").asText()).isEqualTo("부산광역시");
    assertThat(profile.get("industry").asText()).isEqualTo("소프트웨어 개발");
    assertThat(profile.get("licenses")).hasSize(1);
    assertThat(profile.get("licenses").get(0).get("code").asText()).isEqualTo("1468");
    assertThat(profile.get("licenses").get(0).get("name").asText()).isEqualTo("소프트웨어사업자");
  }

  // 3
  @Test
  void 서버_판정은_06_4_자격_판정의_지역_면허와_같다() {
    // Given
    회사_프로필을_채운다();
    qualificationQuestion();
    BidQualificationResponse expected = qualificationService.getQualification(1, NO);

    // When
    runAndWait();

    // Then
    assertThat(client.sentJudgement.get()).containsKeys("region", "license");
    assertThat((Object) json.valueToTree(client.sentJudgement.get().get("region")))
        .isEqualTo(json.valueToTree(expected.region()));
    assertThat((Object) json.valueToTree(client.sentJudgement.get().get("license")))
        .isEqualTo(json.valueToTree(expected.license()));
  }

  // 3
  @Test
  void 성공하면_answer_json과_기준_시각_취소_여부_끝난_시각이_저장된다() throws Exception {
    // Given
    회사_프로필을_채운다();
    long id = qualificationQuestion();

    // When
    runAndWait();

    // Then
    JsonNode saved = json.readTree(text(id, "answer_json"));
    assertThat(saved.has("items")).isTrue();
    assertThat(saved.has("citations")).isTrue();
    assertThat(saved.has("notice")).isTrue();
    assertThat(saved.has("docNotice")).isTrue();
    assertThat(saved.get("items")).hasSize(2);
    assertThat(saved.get("items").get(0).get("name").asText()).isEqualTo("직접생산 확인");
    assertThat(saved.get("items").get(0).get("status").asText()).isEqualTo("MET");
    assertThat(saved.get("items").get(0).get("citations").get(0).asInt()).isEqualTo(1);
    assertThat(saved.get("notice").asText()).isEqualTo("참고용 안내");
    assertThat(saved.get("docNotice").isNull()).isTrue();
    assertThat(time(id, "collected_at")).isEqualTo(NOTICE_COLLECTED_AT);
    assertThat(text(id, "canceled")).isIn("0", "false", "FALSE");
    assertThat(time(id, "finished_at")).isEqualTo(NOW);
  }

  // 4
  @Test
  void 프로필이_빈_회사도_AI를_부르고_값은_null_면허는_빈_목록이다() {
    // Given 회사 10은 이름만 있음
    long id = qualificationQuestion();

    // When
    runAndWait();

    // Then
    assertThat(client.qualificationCalls.get()).isEqualTo(1);
    assertThat(text(id, "status")).isEqualTo("DONE");
    JsonNode profile = json.valueToTree(client.sentProfile.get());
    assertThat(profile.get("scale").isNull()).isTrue();
    assertThat(profile.get("directProduction").isNull()).isTrue();
    assertThat(profile.get("directProductionItems").isNull()).isTrue();
    assertThat(profile.get("region").isNull()).isTrue();
    assertThat(profile.get("industry").isNull()).isTrue();
    assertThat(profile.get("licenses").isArray()).isTrue();
    assertThat(profile.get("licenses")).isEmpty();
  }

  // 5
  @Test
  void qualification이_AI_TIMEOUT이면_FAILED이고_error_code가_남는다() {
    // Given
    client.qualificationError = new AiCallException(AiErrorCode.AI_TIMEOUT);
    long id = qualificationQuestion();

    // When
    runAndWait();

    // Then
    assertThat(client.qualificationCalls.get()).isEqualTo(1);
    assertThat(text(id, "status")).isEqualTo("FAILED");
    assertThat(text(id, "error_code")).isEqualTo("AI_TIMEOUT");
  }

  // 6
  @Test
  void 처리_전에_공고가_없어지면_TARGET_NOT_FOUND이고_AI를_부르지_않는다() {
    // Given
    long id = qualificationQuestion();
    jdbc.update("DELETE FROM bid_region_limit");
    jdbc.update("DELETE FROM bid_notice");

    // When
    runAndWait();

    // Then
    assertThat(client.qualificationCalls.get()).isZero();
    assertThat(text(id, "status")).isEqualTo("FAILED");
    assertThat(text(id, "error_code")).isEqualTo("TARGET_NOT_FOUND");
  }

  // 6
  @Test
  void 처리_전에_회원이_탈퇴하면_AI_FAILED이고_AI를_부르지_않는다() {
    // Given
    long id = qualificationQuestion();
    jdbc.update("UPDATE member SET status = 'INACTIVE' WHERE id = 1");

    // When
    runAndWait();

    // Then
    assertThat(client.qualificationCalls.get()).isZero();
    assertThat(text(id, "status")).isEqualTo("FAILED");
    assertThat(text(id, "error_code")).isEqualTo("AI_FAILED");
  }

  // 7 회귀 보호
  @Test
  void CHAT_질문은_ask를_부르고_qualification은_부르지_않는다() {
    // Given
    long id = insertQuestion("CHAT", "BID", NO);

    // When
    runAndWait();

    // Then
    assertThat(client.askCalls.get()).isEqualTo(1);
    assertThat(client.qualificationCalls.get()).isZero();
    assertThat(text(id, "status")).isEqualTo("DONE");
  }

  // 7 회귀 보호
  @Test
  void CHECKLIST_질문은_checklist를_부르고_qualification은_부르지_않는다() {
    // Given
    jdbc.update(
        "INSERT INTO pre_spec (pre_spec_no, title, raw_json, collected_at)"
            + " VALUES ('R26BD001', '사전규격', '{}', '2026-12-01 09:00:00')");
    long id = insertQuestion("CHECKLIST", "PRE_SPEC", "R26BD001");

    // When
    runAndWait();

    // Then
    assertThat(client.checklistCalls.get()).isEqualTo(1);
    assertThat(client.qualificationCalls.get()).isZero();
    assertThat(text(id, "status")).isEqualTo("DONE");
  }
}
