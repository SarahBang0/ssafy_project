package com.ssafy.bidalarm.ai.worker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.ai.client.AiAnswer;
import com.ssafy.bidalarm.ai.client.AiCallException;
import com.ssafy.bidalarm.ai.client.AiChecklist;
import com.ssafy.bidalarm.ai.client.AiCitation;
import com.ssafy.bidalarm.ai.client.AiClient;
import com.ssafy.bidalarm.ai.client.AiClientProperties;
import com.ssafy.bidalarm.ai.client.AiErrorCode;
import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import com.ssafy.bidalarm.global.client.G2bPreSpec;
import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import com.ssafy.bidalarm.prespec.dto.PreSpecChecklistResponse;
import com.ssafy.bidalarm.prespec.mapper.PreSpecChecklistMapper;
import com.ssafy.bidalarm.prespec.mapper.PreSpecMapper;
import com.ssafy.bidalarm.prespec.service.PreSpecChecklistService;
import com.ssafy.bidalarm.prespec.service.PreSpecCleaner;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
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
 * FR-PRESPEC-02.5 작업자의 준비할 것(CHECKLIST) 처리·저장. 가짜 AiClient + 고정 시계(KST 2026-12-07 10:00) + H2. 케이스
 * 1~7.
 */
@SpringBootTest
class AiQuestionChecklistWorkerTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final Duration WAIT = Duration.ofSeconds(5);
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 7, 10, 0);
  private static final String NO = "R26BD00271675";
  private static final Path SAMPLE =
      Path.of(
          "..",
          "docs",
          "samples",
          "prespec",
          "getPublicPrcureThngInfoServc__20260907-day-999.json");
  private static final String OLD_RESULT_JSON =
      "{\"sections\":[{\"name\":\"제출 서류\",\"items\":[\"옛 서류\"]},"
          + "{\"name\":\"투입 인력\",\"items\":[]},"
          + "{\"name\":\"수행 실적\",\"items\":[]}],"
          + "\"citations\":[],\"notice\":null}";
  private static final LocalDateTime OLD_MADE_AT = LocalDateTime.of(2026, 12, 1, 9, 0, 0);

  private static final List<AiChecklist.Section> FILLED =
      List.of(
          new AiChecklist.Section("제출 서류", List.of("사업자등록증 [근거 1]")),
          new AiChecklist.Section("투입 인력", List.of("기술자 2명")),
          new AiChecklist.Section("수행 실적", List.of("유사 실적 3건")));
  private static final List<AiChecklist.Section> EMPTY =
      List.of(
          new AiChecklist.Section("제출 서류", List.of()),
          new AiChecklist.Section("투입 인력", List.of()),
          new AiChecklist.Section("수행 실적", List.of()));
  private static final List<AiCitation> CITATIONS =
      List.of(new AiCitation(1, "규격서.pdf", "3쪽", "https://example.test/a.pdf"));

  /** checklist·ask를 호출 수와 함께 흉내 내는 가짜 AI 클라이언트. */
  static class FakeAiClient extends AiClient {
    final AtomicInteger checklistCalls = new AtomicInteger();
    final AtomicInteger askCalls = new AtomicInteger();
    volatile AiChecklist checklistResult;
    volatile RuntimeException checklistError;

    FakeAiClient() {
      super(
          RestClient.builder(),
          new AiClientProperties(
              "http://localhost", "k", Duration.ofSeconds(1), Duration.ofSeconds(1)),
          new ObjectMapper());
    }

    @Override
    public AiChecklist checklist(String preSpecNo) {
      checklistCalls.incrementAndGet();
      if (checklistError != null) {
        throw checklistError;
      }
      return checklistResult;
    }

    @Override
    public AiAnswer ask(String targetType, String targetNo, String question) {
      askCalls.incrementAndGet();
      return new AiAnswer("답입니다", List.of(), null, null);
    }
  }

  @Autowired AiQuestionMapper mapper;
  @Autowired PreSpecChecklistMapper checklistMapper;
  @Autowired PreSpecMapper preSpecMapper;
  @Autowired PreSpecChecklistService checklistService;
  @Autowired PlatformTransactionManager txManager;
  @Autowired JdbcTemplate jdbc;

  private final ObjectMapper json = new ObjectMapper();
  private ExecutorService executor;
  private FakeAiClient client;
  private AiQuestionWorker worker;

  @BeforeEach
  void setUp() throws IOException {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'owner@member.test', 'x', '홍길동', 'OWNER', 'ACTIVE')");
    jdbc.update("INSERT INTO bid (bid_no) VALUES ('R26BK001')");
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, raw_json, collected_at)"
            + " VALUES ('R26BK001', '000', 'ACTIVE', '공고', '{}', '2026-12-05 09:00:00')");
    preSpecMapper.upsert(sampleCleaned(), LocalDateTime.of(2026, 12, 5, 10, 0, 0));
    executor = Executors.newCachedThreadPool();
    client = new FakeAiClient();
    client.checklistResult = new AiChecklist(FILLED, CITATIONS, "참고용 안내", null);
    worker = workerWith(checklistMapper);
  }

  @AfterEach
  void tearDown() {
    executor.shutdownNow();
    clean();
  }

  private AiQuestionWorker workerWith(PreSpecChecklistMapper checklist) {
    Clock clock = Clock.fixed(Instant.parse("2026-12-07T01:00:00Z"), KST);
    return new AiQuestionWorker(
        client, mapper, clock, executor, checklist, new TransactionTemplate(txManager));
  }

  private void clean() {
    jdbc.update("DELETE FROM ai_question");
    jdbc.update("DELETE FROM pre_spec_checklist");
    jdbc.update("DELETE FROM pre_spec");
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private CleanedPreSpec sampleCleaned() throws IOException {
    JsonNode items =
        new ObjectMapper()
            .readTree(Files.readString(SAMPLE, StandardCharsets.UTF_8))
            .path("response")
            .path("body")
            .path("items");
    for (JsonNode item : items) {
      if (NO.equals(item.path("bfSpecRgstNo").asText())) {
        Map<String, String> fields = new LinkedHashMap<>();
        item.fields()
            .forEachRemaining(
                e -> fields.put(e.getKey(), e.getValue().isNull() ? null : e.getValue().asText()));
        return new PreSpecCleaner().clean(new G2bPreSpec(fields, item.toString()));
      }
    }
    throw new IllegalStateException("샘플에 " + NO + " 없음");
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

  private long checklistQuestion() {
    return insertQuestion("CHECKLIST", "PRE_SPEC", NO);
  }

  private void 저장본을_넣는다() {
    jdbc.update(
        "INSERT INTO pre_spec_checklist (pre_spec_no, result_json, made_at)"
            + " VALUES (?, ? FORMAT JSON, ?)",
        NO,
        OLD_RESULT_JSON,
        OLD_MADE_AT);
  }

  private void runAndWait() {
    worker.runOnce();
    assertThat(worker.awaitIdle(WAIT)).as("작업자가 제때 끝남").isTrue();
  }

  private String text(long id, String column) {
    return jdbc.queryForObject(
        "SELECT " + column + " FROM ai_question WHERE id = ?", String.class, id);
  }

  private int savedRows() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM pre_spec_checklist", Integer.class);
  }

  private LocalDateTime savedMadeAt() {
    return jdbc.queryForObject(
        "SELECT made_at FROM pre_spec_checklist WHERE pre_spec_no = ?", LocalDateTime.class, NO);
  }

  private List<String> savedSectionItems() {
    return checklistService.get(NO).checklist().sections().stream()
        .flatMap(s -> s.items().stream())
        .toList();
  }

  // 1
  @Test
  void CHECKLIST_질문은_checklist만_부르고_DONE이_된다() {
    // Given
    long id = checklistQuestion();

    // When
    runAndWait();

    // Then
    assertThat(client.checklistCalls.get()).isEqualTo(1);
    assertThat(client.askCalls.get()).isZero();
    assertThat(text(id, "status")).isEqualTo("DONE");
  }

  // 1
  @Test
  void CHECKLIST_성공의_answer_json은_구역_근거_안내_네_칸이다() throws Exception {
    // Given
    long id = checklistQuestion();

    // When
    runAndWait();

    // Then
    JsonNode saved = json.readTree(text(id, "answer_json"));
    assertThat(saved.has("sections")).isTrue();
    assertThat(saved.has("citations")).isTrue();
    assertThat(saved.has("notice")).isTrue();
    assertThat(saved.has("docNotice")).isTrue();
    assertThat(saved.get("sections").get(0).get("name").asText()).isEqualTo("제출 서류");
    assertThat(saved.get("sections").get(0).get("items").get(0).asText())
        .isEqualTo("사업자등록증 [근거 1]");
    assertThat(saved.get("citations").get(0).get("n").asInt()).isEqualTo(1);
    assertThat(saved.get("notice").asText()).isEqualTo("참고용 안내");
    assertThat(saved.get("docNotice").isNull()).isTrue();
  }

  // 2
  @Test
  void 저장본이_없으면_pre_spec_checklist에_한_행이_생기고_02_3_조회가_같은_구역을_준다() {
    // Given
    checklistQuestion();

    // When
    runAndWait();

    // Then
    assertThat(savedRows()).isEqualTo(1);
    PreSpecChecklistResponse.Checklist checklist = checklistService.get(NO).checklist();
    assertThat(checklist.sections())
        .extracting(PreSpecChecklistResponse.Section::name)
        .containsExactly("제출 서류", "투입 인력", "수행 실적");
    assertThat(savedSectionItems()).containsExactly("사업자등록증 [근거 1]", "기술자 2명", "유사 실적 3건");
  }

  // 2
  @Test
  void 저장본의_made_at은_고정_시계_KST_초_단위다() {
    // Given
    checklistQuestion();

    // When
    runAndWait();

    // Then
    assertThat(savedMadeAt()).isEqualTo(NOW);
  }

  // 2
  @Test
  void 이미_저장본이_있으면_덮어쓰고_행은_한_개다() {
    // Given
    저장본을_넣는다();
    checklistQuestion();

    // When
    runAndWait();

    // Then
    assertThat(savedRows()).isEqualTo(1);
    assertThat(savedSectionItems()).containsExactly("사업자등록증 [근거 1]", "기술자 2명", "유사 실적 3건");
    assertThat(savedMadeAt()).isEqualTo(NOW);
  }

  // 3
  @Test
  void docNotice가_있으면_DONE이지만_저장하지_않고_있던_저장본은_그대로다() {
    // Given
    저장본을_넣는다();
    client.checklistResult = new AiChecklist(FILLED, CITATIONS, null, "문서를 읽지 못했어요");
    long id = checklistQuestion();

    // When
    runAndWait();

    // Then
    assertThat(text(id, "status")).isEqualTo("DONE");
    assertThat(savedRows()).isEqualTo(1);
    assertThat(savedMadeAt()).isEqualTo(OLD_MADE_AT);
    assertThat(savedSectionItems()).containsExactly("옛 서류");
  }

  // 4
  @Test
  void 모든_구역이_비면_DONE이지만_저장하지_않는다() {
    // Given
    client.checklistResult = new AiChecklist(EMPTY, List.of(), null, null);
    long id = checklistQuestion();

    // When
    runAndWait();

    // Then
    assertThat(text(id, "status")).isEqualTo("DONE");
    assertThat(savedRows()).isZero();
  }

  // 5
  @Test
  void checklist가_AI_TIMEOUT이면_FAILED이고_있던_저장본은_그대로다() {
    // Given
    저장본을_넣는다();
    client.checklistError = new AiCallException(AiErrorCode.AI_TIMEOUT);
    long id = checklistQuestion();

    // When
    runAndWait();

    // Then
    assertThat(text(id, "status")).isEqualTo("FAILED");
    assertThat(text(id, "error_code")).isEqualTo("AI_TIMEOUT");
    assertThat(savedRows()).isEqualTo(1);
    assertThat(savedMadeAt()).isEqualTo(OLD_MADE_AT);
    assertThat(savedSectionItems()).containsExactly("옛 서류");
  }

  // 6
  @Test
  void 저장이_예외를_던지면_질문은_DONE이_아니고_FAILED_AI_FAILED이며_저장본은_없다() {
    // Given
    PreSpecChecklistMapper failing =
        mock(PreSpecChecklistMapper.class, delegatesTo(checklistMapper));
    doThrow(new IllegalStateException("저장 실패"))
        .when(failing)
        .upsert(anyString(), anyString(), any(LocalDateTime.class));
    worker = workerWith(failing);
    long id = checklistQuestion();

    // When
    runAndWait();

    // Then
    assertThat(text(id, "status")).isEqualTo("FAILED");
    assertThat(text(id, "error_code")).isEqualTo("AI_FAILED");
    assertThat(text(id, "answer_json")).isNull();
    assertThat(savedRows()).isZero();
  }

  // 7 회귀 보호
  @Test
  void CHAT_질문은_ask를_부르고_DONE이_된다() {
    // Given
    long id = insertQuestion("CHAT", "BID", "R26BK001");

    // When
    runAndWait();

    // Then
    assertThat(client.askCalls.get()).isEqualTo(1);
    assertThat(client.checklistCalls.get()).isZero();
    assertThat(text(id, "status")).isEqualTo("DONE");
  }
}
