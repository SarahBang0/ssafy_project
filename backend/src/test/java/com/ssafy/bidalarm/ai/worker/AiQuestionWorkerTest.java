package com.ssafy.bidalarm.ai.worker;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.ai.client.AiAnswer;
import com.ssafy.bidalarm.ai.client.AiCallException;
import com.ssafy.bidalarm.ai.client.AiCitation;
import com.ssafy.bidalarm.ai.client.AiClient;
import com.ssafy.bidalarm.ai.client.AiClientProperties;
import com.ssafy.bidalarm.ai.client.AiErrorCode;
import com.ssafy.bidalarm.ai.mapper.AiQuestionMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.client.RestClient;

/**
 * FR-AI-01.8 작업자. 가짜 AiClient + 고정 시계(KST 2026-12-07 10:00) + H2. 스케줄러 없이 runOnce()를 직접 부른다. 3개
 * 제한·자리 반납·상태 바꾸기·기준 시각 적기는 여기서만 본다(D-70).
 */
@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class AiQuestionWorkerTest {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final Duration WAIT = Duration.ofSeconds(5);
  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 7, 10, 0);
  private static final LocalDateTime BID_000 = LocalDateTime.of(2026, 12, 5, 9, 0);
  private static final LocalDateTime BID_001 = LocalDateTime.of(2026, 12, 6, 9, 0);
  private static final LocalDateTime PRE_SPEC_AT = LocalDateTime.of(2026, 12, 1, 9, 0);
  private static final AiAnswer ANSWER =
      new AiAnswer(
          "답입니다",
          List.of(
              new AiCitation(1, "공고문", "3쪽", "https://example.test/a"),
              new AiCitation(2, "과업지시서", "7쪽", "https://example.test/b")),
          "참고용 안내",
          "문서 안내");

  /** 질문 문장별로 풀어 줄 때까지 멈추거나 바로 답하는 가짜 AI 클라이언트. */
  static class FakeAiClient extends AiClient {
    interface Behavior {
      AiAnswer answer(String targetType, String targetNo, String question) throws Exception;
    }

    final AtomicInteger calls = new AtomicInteger();
    final CountDownLatch threeStarted = new CountDownLatch(3);
    final Map<String, CompletableFuture<AiAnswer>> gates = new ConcurrentHashMap<>();
    volatile Behavior behavior;

    FakeAiClient() {
      super(
          RestClient.builder(),
          new AiClientProperties(
              "http://localhost", "k", Duration.ofSeconds(1), Duration.ofSeconds(1)),
          new ObjectMapper());
    }

    @Override
    public AiAnswer ask(String targetType, String targetNo, String question) {
      calls.incrementAndGet();
      threeStarted.countDown();
      try {
        if (behavior != null) {
          return behavior.answer(targetType, targetNo, question);
        }
        CompletableFuture<AiAnswer> gate =
            gates.computeIfAbsent(question, q -> new CompletableFuture<>());
        return gate.get(5, TimeUnit.SECONDS);
      } catch (ExecutionException e) {
        throw (RuntimeException) e.getCause();
      } catch (RuntimeException e) {
        throw e;
      } catch (Exception e) {
        throw new IllegalStateException(e);
      }
    }

    void gate(String question, AiAnswer answer) {
      gates.computeIfAbsent(question, q -> new CompletableFuture<>()).complete(answer);
    }

    void gateFail(String question, RuntimeException error) {
      gates.computeIfAbsent(question, q -> new CompletableFuture<>()).completeExceptionally(error);
    }
  }

  @Autowired AiQuestionMapper mapper;
  @Autowired JdbcTemplate jdbc;

  private final ObjectMapper json = new ObjectMapper();
  private ExecutorService executor;
  private FakeAiClient client;
  private AiQuestionWorker worker;

  @BeforeEach
  void setUp() {
    clean();
    jdbc.update("INSERT INTO company (id, name) VALUES (10, '가나다건설')");
    jdbc.update(
        "INSERT INTO member (id, company_id, email, password_hash, name, role, status)"
            + " VALUES (1, 10, 'owner@member.test', 'x', '홍길동', 'OWNER', 'ACTIVE')");
    jdbc.update("INSERT INTO bid (bid_no) VALUES ('R26BK001')");
    insertNotice("000", "ACTIVE", BID_000);
    jdbc.update(
        "INSERT INTO pre_spec (pre_spec_no, title, raw_json, collected_at)"
            + " VALUES ('R26BD001', '사전규격', '{}', '2026-12-01 09:00:00')");
    executor = Executors.newCachedThreadPool();
    client = new FakeAiClient();
    Clock clock = Clock.fixed(Instant.parse("2026-12-07T01:00:00Z"), KST);
    worker = new AiQuestionWorker(client, mapper, clock, executor);
  }

  @AfterEach
  void tearDown() {
    executor.shutdownNow();
    clean();
  }

  private void clean() {
    jdbc.update("DELETE FROM ai_question");
    jdbc.update("DELETE FROM pre_spec");
    jdbc.update("DELETE FROM bid_notice");
    jdbc.update("DELETE FROM bid");
    jdbc.update("DELETE FROM refresh_token");
    jdbc.update("DELETE FROM member");
    jdbc.update("DELETE FROM company");
  }

  private void insertNotice(String ord, String status, LocalDateTime collectedAt) {
    jdbc.update(
        "INSERT INTO bid_notice (bid_no, bid_ord, status, title, raw_json, collected_at)"
            + " VALUES ('R26BK001', ?, ?, '공고', '{}', ?)",
        ord,
        status,
        collectedAt);
  }

  private long insertQuestion(String type, String no, String question, String createdAt) {
    jdbc.update(
        "INSERT INTO ai_question (member_id, target_type, target_no, question, status, created_at)"
            + " VALUES (1, ?, ?, ?, 'PENDING', ?)",
        type,
        no,
        question,
        createdAt);
    return jdbc.queryForObject("SELECT MAX(id) FROM ai_question", Long.class);
  }

  private long bidQuestion() {
    return insertQuestion("BID", "R26BK001", "질문", "2026-12-07 09:59:00");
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
    return jdbc.query(
        "SELECT " + column + " FROM ai_question WHERE id = ?",
        rs -> {
          rs.next();
          return rs.getObject(1, LocalDateTime.class);
        },
        id);
  }

  private Boolean flag(long id) {
    return jdbc.query(
        "SELECT canceled FROM ai_question WHERE id = ?",
        rs -> {
          rs.next();
          Object v = rs.getObject(1);
          return v == null ? null : rs.getBoolean(1);
        },
        id);
  }

  private String status(long id) {
    return text(id, "status");
  }

  // 1
  @Test
  void 공고_질문이_성공하면_DONE이고_시작_끝_시각은_고정_시계다() {
    // Given PENDING 공고 질문 1개, 가짜가 답 4칸을 줌
    long id = bidQuestion();
    client.behavior = (t, n, q) -> ANSWER;

    // When
    runAndWait();

    // Then
    assertThat(status(id)).isEqualTo("DONE");
    assertThat(text(id, "error_code")).isNull();
    assertThat(time(id, "started_at")).isEqualTo(NOW);
    assertThat(time(id, "finished_at")).isEqualTo(NOW);
  }

  // 1
  @Test
  void 성공한_답의_answer_json은_AI_답_4칸_그대로다() throws Exception {
    // Given
    long id = bidQuestion();
    client.behavior = (t, n, q) -> ANSWER;

    // When
    runAndWait();

    // Then
    JsonNode root = json.readTree(text(id, "answer_json"));
    assertThat(root.fieldNames())
        .toIterable()
        .containsExactlyInAnyOrder("answer", "citations", "notice", "docNotice");
    assertThat(root.get("answer").asText()).isEqualTo("답입니다");
    assertThat(root.get("notice").asText()).isEqualTo("참고용 안내");
    assertThat(root.get("docNotice").asText()).isEqualTo("문서 안내");
    JsonNode citations = root.get("citations");
    assertThat(citations).hasSize(2);
    assertThat(citations.get(0).get("n").asInt()).isEqualTo(1);
    assertThat(citations.get(0).get("title").asText()).isEqualTo("공고문");
    assertThat(citations.get(0).get("location").asText()).isEqualTo("3쪽");
    assertThat(citations.get(0).get("url").asText()).isEqualTo("https://example.test/a");
    assertThat(citations.get(1).get("n").asInt()).isEqualTo(2);
  }

  // 1
  @Test
  void 최신_차수가_ACTIVE면_collected_at은_그_값이고_canceled는_false다() {
    // Given 차수 000 ACTIVE 하나
    long id = bidQuestion();
    client.behavior = (t, n, q) -> ANSWER;

    // When
    runAndWait();

    // Then
    assertThat(time(id, "collected_at")).isEqualTo(BID_000);
    assertThat(flag(id)).isFalse();
  }

  // 2
  @Test
  void 최신_차수가_CANCELED면_canceled는_true이고_collected_at은_최신_차수_값이다() {
    // Given 000 ACTIVE(이른 값), 001 CANCELED(늦은 값)
    insertNotice("001", "CANCELED", BID_001);
    long id = bidQuestion();
    client.behavior = (t, n, q) -> ANSWER;

    // When
    runAndWait();

    // Then
    assertThat(status(id)).isEqualTo("DONE");
    assertThat(flag(id)).isTrue();
    assertThat(time(id, "collected_at")).isEqualTo(BID_001);
  }

  // 3
  @Test
  void 사전규격_질문이_성공하면_collected_at은_사전규격_값이고_canceled는_NULL이다() {
    // Given 사전규격 질문
    long id = insertQuestion("PRE_SPEC", "R26BD001", "질문", "2026-12-07 09:59:00");
    client.behavior = (t, n, q) -> ANSWER;

    // When
    runAndWait();

    // Then
    assertThat(status(id)).isEqualTo("DONE");
    assertThat(time(id, "collected_at")).isEqualTo(PRE_SPEC_AT);
    assertThat(flag(id)).isNull();
  }

  // 4
  @ParameterizedTest
  @EnumSource(AiErrorCode.class)
  void AI_호출이_AiCallException으로_실패하면_FAILED에_그_코드와_끝_시각이_적힌다(AiErrorCode code) {
    // Given 가짜가 AiCallException
    long id = bidQuestion();
    client.behavior =
        (t, n, q) -> {
          throw new AiCallException(code);
        };

    // When
    runAndWait();

    // Then
    assertThat(status(id)).isEqualTo("FAILED");
    assertThat(text(id, "error_code")).isEqualTo(code.name());
    assertThat(time(id, "finished_at")).isEqualTo(NOW);
  }

  // 4
  @ParameterizedTest
  @EnumSource(AiErrorCode.class)
  void 실패한_질문은_answer_json_collected_at_canceled가_비어_있다(AiErrorCode code) {
    // Given 가짜가 AiCallException
    long id = bidQuestion();
    client.behavior =
        (t, n, q) -> {
          throw new AiCallException(code);
        };

    // When
    runAndWait();

    // Then
    assertThat(text(id, "answer_json")).isNull();
    assertThat(time(id, "collected_at")).isNull();
    assertThat(flag(id)).isNull();
  }

  // 5
  @Test
  void 가짜가_예상_못_한_RuntimeException을_던지면_FAILED_AI_FAILED다() {
    // Given
    long id = bidQuestion();
    client.behavior =
        (t, n, q) -> {
          throw new RuntimeException("뜻밖의 오류");
        };

    // When
    runAndWait();

    // Then
    assertThat(status(id)).isEqualTo("FAILED");
    assertThat(text(id, "error_code")).isEqualTo("AI_FAILED");
  }

  // BUG-1820
  @Test
  void 예상_못_한_예외가_나면_로그에_질문_id_작업_종류_예외_이름이_남고_예외_메시지는_없다(CapturedOutput output) {
    // Given 예외 메시지에 질문 글자가 든 RuntimeException
    long id = insertQuestion("BID", "R26BK001", "비밀 질문 글자", "2026-12-07 09:59:00");
    client.behavior =
        (t, n, q) -> {
          throw new IllegalStateException("처리 실패: " + q);
        };

    // When
    runAndWait();

    // Then
    assertThat(status(id)).isEqualTo("FAILED");
    assertThat(text(id, "error_code")).isEqualTo("AI_FAILED");
    assertThat(output.getAll().lines().filter(l -> l.contains("WARN")))
        .anySatisfy(
            l ->
                assertThat(l)
                    .containsPattern("id=" + id + "\\b")
                    .contains("CHAT")
                    .contains("IllegalStateException"));
    assertThat(output.getAll()).doesNotContain("비밀 질문 글자");
  }

  // 6
  @Test
  void 답하는_사이_대상_공고가_지워지면_FAILED_TARGET_NOT_FOUND이고_answer_json은_NULL이다() {
    // Given 가짜가 답하기 전에 대상 행을 지움
    long id = bidQuestion();
    client.behavior =
        (t, n, q) -> {
          jdbc.update("DELETE FROM bid_notice WHERE bid_no = 'R26BK001'");
          jdbc.update("DELETE FROM bid WHERE bid_no = 'R26BK001'");
          return ANSWER;
        };

    // When
    runAndWait();

    // Then
    assertThat(status(id)).isEqualTo("FAILED");
    assertThat(text(id, "error_code")).isEqualTo("TARGET_NOT_FOUND");
    assertThat(text(id, "answer_json")).isNull();
  }

  /** 삽입 순서와 정렬 순서가 다르게 5개를 넣고 정렬 순서대로 id를 돌려준다 [r1..r5]. */
  private long[] insertFiveOutOfOrder() {
    long late = insertQuestion("BID", "R26BK001", "r5", "2026-12-07 09:59:50");
    long mid = insertQuestion("BID", "R26BK001", "r3", "2026-12-07 09:59:00");
    long tieFirst = insertQuestion("BID", "R26BK001", "r1", "2026-12-07 09:58:00");
    long tieSecond = insertQuestion("BID", "R26BK001", "r2", "2026-12-07 09:58:00");
    long later = insertQuestion("BID", "R26BK001", "r4", "2026-12-07 09:59:30");
    return new long[] {tieFirst, tieSecond, mid, later, late};
  }

  private void awaitThreeCalls() throws InterruptedException {
    assertThat(client.threeStarted.await(5, TimeUnit.SECONDS)).as("가짜가 3번 불림").isTrue();
  }

  // 7
  @Test
  void 한_번_돌면_created_at_id_순_앞_3개만_RUNNING이_되고_started_at이_적힌다() throws Exception {
    // Given PENDING 5개, 가짜는 풀어 줄 때까지 멈춤
    long[] ids = insertFiveOutOfOrder();

    // When
    worker.runOnce();
    awaitThreeCalls();

    // Then
    assertThat(status(ids[0])).isEqualTo("RUNNING");
    assertThat(status(ids[1])).isEqualTo("RUNNING");
    assertThat(status(ids[2])).isEqualTo("RUNNING");
    assertThat(time(ids[0], "started_at")).isEqualTo(NOW);
    assertThat(time(ids[1], "started_at")).isEqualTo(NOW);
    assertThat(time(ids[2], "started_at")).isEqualTo(NOW);
    release();
  }

  // 7
  @Test
  void 한_번_돌면_뒤의_2개는_PENDING으로_남고_가짜는_3번만_불린다() throws Exception {
    // Given
    long[] ids = insertFiveOutOfOrder();

    // When
    worker.runOnce();
    awaitThreeCalls();

    // Then
    assertThat(status(ids[3])).isEqualTo("PENDING");
    assertThat(status(ids[4])).isEqualTo("PENDING");
    assertThat(client.calls.get()).isEqualTo(3);
    release();
  }

  private void release() {
    for (String q : List.of("r1", "r2", "r3", "r4", "r5")) {
      client.gate(q, ANSWER);
    }
    worker.awaitIdle(WAIT);
  }

  // 8
  @Test
  void 풀린_자리만큼_다음_돌기에서_남은_질문이_처리된다() throws Exception {
    // Given 7 상태에서 r1 실패, r2 시간 초과, r3 성공으로 풂. r4·r5는 바로 답함
    long[] ids = insertFiveOutOfOrder();
    client.gate("r4", ANSWER);
    client.gate("r5", ANSWER);
    worker.runOnce();
    awaitThreeCalls();
    client.gateFail("r1", new AiCallException(AiErrorCode.AI_FAILED));
    client.gateFail("r2", new AiCallException(AiErrorCode.AI_TIMEOUT));
    client.gate("r3", ANSWER);
    assertThat(worker.awaitIdle(WAIT)).isTrue();

    // When 한 번 더 돌기
    runAndWait();

    // Then
    assertThat(status(ids[0])).isEqualTo("FAILED");
    assertThat(text(ids[0], "error_code")).isEqualTo("AI_FAILED");
    assertThat(status(ids[1])).isEqualTo("FAILED");
    assertThat(text(ids[1], "error_code")).isEqualTo("AI_TIMEOUT");
    assertThat(status(ids[2])).isEqualTo("DONE");
    assertThat(status(ids[3])).isEqualTo("DONE");
    assertThat(status(ids[4])).isEqualTo("DONE");
    assertThat(client.calls.get()).isEqualTo(5);
  }

  // 9
  @Test
  void 같은_질문을_두_번_가져가려_하면_첫_번째만_1행이고_두_번째는_0행이다() {
    // Given PENDING 질문 하나
    long id = bidQuestion();

    // When
    int first = mapper.claim(id, NOW);
    int second = mapper.claim(id, NOW);

    // Then
    assertThat(first).isEqualTo(1);
    assertThat(second).isZero();
  }

  // 9
  @Test
  void 이미_RUNNING인_질문만_있으면_돌아도_가짜를_부르지_않는다() {
    // Given RUNNING 질문만 있다
    long id = bidQuestion();
    jdbc.update("UPDATE ai_question SET status = 'RUNNING' WHERE id = ?", id);

    // When
    runAndWait();

    // Then
    assertThat(client.calls.get()).isZero();
    assertThat(status(id)).isEqualTo("RUNNING");
  }
}
