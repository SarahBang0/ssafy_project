package com.ssafy.bidalarm.ai.client;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;

/** FR-AI-01.6 케이스 2~10·12. AI 서버는 JDK 가짜 HTTP 서버다. */
class AiClientTest {

  private static final String KEY = "KEY-SECRET-9f3a";
  private static final String QUESTION_MARK = "QMARK-질문표지-7731";
  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final String OK_BODY =
      "{\"answer\":\"답변 [1][2]\",\"citations\":["
          + "{\"n\":1,\"title\":\"공고문\",\"location\":\"3쪽\",\"url\":\"https://example.com/a.hwp\"},"
          + "{\"n\":2,\"title\":\"과업지시서\",\"location\":\"5쪽\",\"url\":null}],"
          + "\"notice\":null,\"docNotice\":\"일부 문서는 읽지 못했어요.\"}";

  private static final String CHECKLIST_OK_BODY =
      "{\"sections\":[{\"name\":\"제출 서류\",\"items\":[\"사업자등록증 [근거 1]\"]}],"
          + "\"citations\":[{\"n\":1,\"title\":\"규격서.pdf\",\"location\":\"3쪽\",\"url\":null}],"
          + "\"notice\":\"참고용 안내\",\"docNotice\":null}";
  private static final String QUALIFICATION_OK_BODY =
      "{\"items\":[{\"name\":\"기업 규모\",\"requirement\":\"중소기업\","
          + "\"companyValue\":null,\"status\":\"UNKNOWN\",\"citations\":[]}],"
          + "\"citations\":[],\"notice\":\"참고용 안내\",\"docNotice\":null}";

  private HttpServer http;
  private final AtomicReference<String> upgradeHeader = new AtomicReference<>();
  private final AtomicReference<String> http2SettingsHeader = new AtomicReference<>();
  private final AtomicReference<String> connectionHeader = new AtomicReference<>();
  private final AtomicInteger requests = new AtomicInteger();
  private final AtomicReference<String> method = new AtomicReference<>();
  private final AtomicReference<String> path = new AtomicReference<>();
  private final AtomicReference<String> keyHeader = new AtomicReference<>();
  private final AtomicReference<String> body = new AtomicReference<>();
  private volatile int status = 200;
  private volatile String responseBody = OK_BODY;
  private volatile long delayMillis = 0;

  private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
  private Logger root;
  private Level rootLevel;

  @BeforeEach
  void setUp() throws IOException {
    http = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    http.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
    http.createContext(
        "/",
        exchange -> {
          requests.incrementAndGet();
          method.set(exchange.getRequestMethod());
          path.set(exchange.getRequestURI().getRawPath());
          keyHeader.set(exchange.getRequestHeaders().getFirst("X-Internal-Key"));
          upgradeHeader.set(exchange.getRequestHeaders().getFirst("Upgrade"));
          http2SettingsHeader.set(exchange.getRequestHeaders().getFirst("HTTP2-Settings"));
          connectionHeader.set(exchange.getRequestHeaders().getFirst("Connection"));
          body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
          if (delayMillis > 0) {
            try {
              Thread.sleep(delayMillis);
            } catch (InterruptedException e) {
              Thread.currentThread().interrupt();
            }
          }
          try {
            byte[] bytes = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            if (bytes.length == 0) {
              exchange.sendResponseHeaders(status, -1);
            } else {
              exchange.sendResponseHeaders(status, bytes.length);
              exchange.getResponseBody().write(bytes);
            }
          } catch (IOException ignored) {
            // 클라이언트가 먼저 끊은 경우(시간 초과)
          } finally {
            exchange.close();
          }
        });
    http.start();
    root = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
    rootLevel = root.getLevel();
    root.setLevel(Level.DEBUG);
    appender.start();
    root.addAppender(appender);
  }

  @AfterEach
  void tearDown() {
    http.stop(0);
    root.detachAppender(appender);
    root.setLevel(rootLevel);
  }

  // ---------- 도우미 ----------

  private String serverUrl() {
    return "http://127.0.0.1:" + http.getAddress().getPort();
  }

  private AiClient client(String baseUrl, String key, Duration readTimeout) {
    AiClientProperties props =
        new AiClientProperties(baseUrl, key, Duration.ofSeconds(3), readTimeout);
    return new AiClientConfig().aiClient(props, MAPPER);
  }

  private AiClient client() {
    return client(serverUrl(), KEY, Duration.ofSeconds(5));
  }

  private void serve(int status, String responseBody) {
    this.status = status;
    this.responseBody = responseBody;
  }

  private AiCallException failure(AiClient client) {
    Throwable thrown =
        org.assertj.core.api.Assertions.catchThrowable(
            () -> client.ask("BID", "R26BK001", "질문 " + QUESTION_MARK));
    assertThat(thrown).isInstanceOf(AiCallException.class);
    return (AiCallException) thrown;
  }

  private static int closedPort() throws IOException {
    try (ServerSocket socket = new ServerSocket(0)) {
      return socket.getLocalPort();
    }
  }

  private String allLogText() {
    // 다른 테스트의 남은 스레드가 같은 appender에 쓰므로, 잠그고 복사한 뒤 순회한다
    List<ILoggingEvent> events;
    synchronized (appender) {
      events = new ArrayList<>(appender.list);
    }
    StringBuilder text = new StringBuilder();
    for (ILoggingEvent event : events) {
      text.append(event.getFormattedMessage()).append('\n');
      IThrowableProxy proxy = event.getThrowableProxy();
      if (proxy != null) {
        text.append(ThrowableProxyUtil.asString(proxy)).append('\n');
      }
    }
    return text.toString();
  }

  private static String throwableText(Throwable t) {
    StringBuilder text = new StringBuilder();
    for (Throwable c = t; c != null; c = c.getCause()) {
      text.append(c).append('\n').append(c.getMessage()).append('\n');
      for (Throwable s : c.getSuppressed()) {
        text.append(s).append('\n');
      }
    }
    return text.toString();
  }

  // ---------- 2 정상 ----------

  // 2
  @Test
  void 정상_응답은_AiAnswer로_모든_칸이_그대로_바뀐다() {
    // Given
    serve(200, OK_BODY);

    // When
    AiAnswer answer = client().ask("BID", "R26BK001", "질문");

    // Then
    assertThat(answer.answer()).isEqualTo("답변 [1][2]");
    assertThat(answer.citations())
        .containsExactly(
            new AiCitation(1, "공고문", "3쪽", "https://example.com/a.hwp"),
            new AiCitation(2, "과업지시서", "5쪽", null));
    assertThat(answer.notice()).isNull();
    assertThat(answer.docNotice()).isEqualTo("일부 문서는 읽지 못했어요.");
  }

  // 2
  @Test
  void 요청은_POST_ask에_키_헤더와_JSON_본문을_싣는다() throws IOException {
    // Given
    serve(200, OK_BODY);

    // When
    client().ask("BID", "R26BK001", "질문");

    // Then
    assertThat(requests.get()).isEqualTo(1);
    assertThat(method.get()).isEqualTo("POST");
    assertThat(path.get()).isEqualTo("/ask");
    assertThat(keyHeader.get()).isEqualTo(KEY);
    Map<String, Object> sent = MAPPER.readValue(body.get(), new TypeReference<>() {});
    assertThat(sent)
        .containsOnlyKeys("targetType", "targetNo", "question")
        .containsEntry("targetType", "BID")
        .containsEntry("targetNo", "R26BK001")
        .containsEntry("question", "질문");
  }

  // BUG-1027
  @ParameterizedTest
  @ValueSource(strings = {"ask", "qualification", "checklist"})
  void 평문_http_요청에_h2c_업그레이드_헤더를_붙이지_않고_본문을_그대로_싣는다(String call) throws IOException {
    // Given
    AiClient client = client();
    String sentMarker;
    switch (call) {
      case "ask" -> {
        serve(200, OK_BODY);
        sentMarker = "targetNo";
      }
      case "qualification" -> {
        serve(200, QUALIFICATION_OK_BODY);
        sentMarker = "bidNo";
      }
      default -> {
        serve(200, CHECKLIST_OK_BODY);
        sentMarker = "preSpecNo";
      }
    }

    // When
    switch (call) {
      case "ask" -> client.ask("BID", "R26BK001", "질문");
      case "qualification" ->
          client.qualification("R26BK001", Map.of("scale", "SME"), Map.of("region", "MET"));
      default -> client.checklist("R26BD00310745");
    }

    // Then
    assertThat(requests.get()).isEqualTo(1);
    assertThat(upgradeHeader.get()).isNull();
    assertThat(http2SettingsHeader.get()).isNull();
    assertThat(connectionHeader.get() == null ? "" : connectionHeader.get().toLowerCase())
        .doesNotContain("upgrade");
    Map<String, Object> sent = MAPPER.readValue(body.get(), new TypeReference<>() {});
    assertThat(sent).containsKey(sentMarker);
  }

  // ---------- 3~7 실패 분류 ----------

  // 3
  @Test
  void 응답_제한을_넘으면_AI_TIMEOUT이고_한_번만_부른다() {
    // Given
    delayMillis = 3000;
    AiClient client = client(serverUrl(), KEY, Duration.ofSeconds(1));

    // When
    AiCallException e = failure(client);

    // Then
    assertThat(e.code()).isEqualTo(AiErrorCode.AI_TIMEOUT);
    assertThat(requests.get()).isEqualTo(1);
  }

  // 4
  @Test
  void 연결할_수_없으면_AI_UNAVAILABLE이다() throws IOException {
    // Given
    AiClient client = client("http://127.0.0.1:" + closedPort(), KEY, Duration.ofSeconds(5));

    // When
    AiCallException e = failure(client);

    // Then
    assertThat(e.code()).isEqualTo(AiErrorCode.AI_UNAVAILABLE);
  }

  // 5
  @ParameterizedTest(name = "{0} {1}")
  @CsvSource(
      delimiter = '|',
      value = {"503||빈 본문", "500|<html><body>Bad Gateway</body></html>|HTML 본문"})
  void 본문에_code가_없는_5xx는_AI_UNAVAILABLE이다(int code, String text, String label) {
    // Given
    serve(code, text == null ? "" : text);

    // When
    AiCallException e = failure(client());

    // Then
    assertThat(e.code()).isEqualTo(AiErrorCode.AI_UNAVAILABLE);
  }

  // 6
  @ParameterizedTest
  @ValueSource(ints = {500, 502})
  void 본문_code가_AI_FAILED인_5xx는_AI_FAILED이고_한_번만_부른다(int code) {
    // Given
    serve(code, "{\"code\":\"AI_FAILED\"}");

    // When
    AiCallException e = failure(client());

    // Then
    assertThat(e.code()).isEqualTo(AiErrorCode.AI_FAILED);
    assertThat(requests.get()).isEqualTo(1);
  }

  // 7
  @Test
  void 대상이_없다는_404는_TARGET_NOT_FOUND다() {
    // Given
    serve(404, "{\"code\":\"TARGET_NOT_FOUND\"}");

    // When
    AiCallException e = failure(client());

    // Then
    assertThat(e.code()).isEqualTo(AiErrorCode.TARGET_NOT_FOUND);
  }

  // 8
  @ParameterizedTest
  @CsvSource({"401,UNAUTHORIZED,true", "400,INVALID_INPUT,false"})
  void 그_밖의_4xx는_AI_FAILED이고_키_거절_로그는_401일_때만_있다(int code, String errorCode, boolean keyRejected) {
    // Given
    serve(code, "{\"code\":\"" + errorCode + "\"}");

    // When
    AiCallException e = failure(client());

    // Then
    assertThat(e.code()).isEqualTo(AiErrorCode.AI_FAILED);
    assertThat(allLogText().contains("AI 서버 키 거절")).isEqualTo(keyRejected);
    assertThat(allLogText()).doesNotContain(KEY);
  }

  // 9
  @ParameterizedTest
  @ValueSource(strings = {"this is not json", "{\"citations\":[]}"})
  void 정상_상태인데_본문이_깨졌거나_answer가_없으면_AI_FAILED다(String text) {
    // Given
    serve(200, text);

    // When
    AiCallException e = failure(client());

    // Then
    assertThat(e.code()).isEqualTo(AiErrorCode.AI_FAILED);
  }

  // ---------- 10 빈 설정 ----------

  // 10
  @ParameterizedTest
  @CsvSource(value = {"EMPTY_URL", "EMPTY_KEY"})
  void 주소나_키가_비어_있으면_부르지_않고_AI_UNAVAILABLE이다(String which) {
    // Given
    AiClient client =
        which.equals("EMPTY_URL")
            ? client("", KEY, Duration.ofSeconds(5))
            : client(serverUrl(), "", Duration.ofSeconds(5));

    // When
    AiCallException e = failure(client);

    // Then
    assertThat(e.code()).isEqualTo(AiErrorCode.AI_UNAVAILABLE);
    assertThat(requests.get()).isZero();
    assertThat(allLogText()).contains("AI 서버 설정이 비어 있어요");
  }

  // ---------- 12 질문·키 비노출 ----------

  // 12
  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = {"TIMEOUT", "UNAUTHORIZED", "AI_FAILED"})
  void 실패해도_로그와_예외에_질문_글자와_키가_없다(String scenario) {
    // Given
    AiClient client = client();
    switch (scenario) {
      case "TIMEOUT" -> {
        delayMillis = 3000;
        client = client(serverUrl(), KEY, Duration.ofSeconds(1));
      }
      case "UNAUTHORIZED" -> serve(401, "{\"code\":\"UNAUTHORIZED\"}");
      default -> serve(500, "{\"code\":\"AI_FAILED\"}");
    }

    // When
    AiCallException e = failure(client);

    // Then
    String logs = allLogText();
    String thrown = throwableText(e);
    assertThat(logs).doesNotContain(QUESTION_MARK).doesNotContain(KEY);
    assertThat(thrown).doesNotContain(QUESTION_MARK).doesNotContain(KEY);
  }
}
