package com.ssafy.bidalarm.ai.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** FR-PRESPEC-02.5 케이스 8. AI 서버는 JDK 가짜 HTTP 서버다. */
class AiClientChecklistTest {

  private static final String KEY = "KEY-SECRET-9f3a";
  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final String OK_BODY =
      "{\"sections\":["
          + "{\"name\":\"제출 서류\",\"items\":[\"사업자등록증 [근거 1]\"]},"
          + "{\"name\":\"투입 인력\",\"items\":[]},"
          + "{\"name\":\"수행 실적\",\"items\":[\"유사 실적 3건\"]}],"
          + "\"citations\":[{\"n\":1,\"title\":\"규격서.pdf\",\"location\":\"3쪽\",\"url\":null}],"
          + "\"notice\":\"참고용 안내\",\"docNotice\":null}";

  private HttpServer http;
  private final AtomicReference<String> method = new AtomicReference<>();
  private final AtomicReference<String> path = new AtomicReference<>();
  private final AtomicReference<String> keyHeader = new AtomicReference<>();
  private final AtomicReference<String> body = new AtomicReference<>();
  private volatile int status = 200;
  private volatile String responseBody = OK_BODY;

  @BeforeEach
  void setUp() throws IOException {
    http = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    http.createContext(
        "/",
        exchange -> {
          method.set(exchange.getRequestMethod());
          path.set(exchange.getRequestURI().getRawPath());
          keyHeader.set(exchange.getRequestHeaders().getFirst("X-Internal-Key"));
          body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
          byte[] bytes = responseBody.getBytes(StandardCharsets.UTF_8);
          exchange.getResponseHeaders().add("Content-Type", "application/json");
          exchange.sendResponseHeaders(status, bytes.length);
          exchange.getResponseBody().write(bytes);
          exchange.close();
        });
    http.start();
  }

  @AfterEach
  void tearDown() {
    http.stop(0);
  }

  private AiClient client() {
    AiClientProperties props =
        new AiClientProperties(
            "http://127.0.0.1:" + http.getAddress().getPort(),
            KEY,
            Duration.ofSeconds(3),
            Duration.ofSeconds(5));
    return new AiClientConfig().aiClient(props, MAPPER);
  }

  // 8
  @Test
  void 요청은_POST_checklist에_키_헤더와_preSpecNo_본문을_싣는다() throws IOException {
    // Given
    status = 200;

    // When
    Throwable thrown = catchThrowable(() -> client().checklist("R26BD00310745"));

    // Then
    assertThat(thrown).isNull();
    assertThat(method.get()).isEqualTo("POST");
    assertThat(path.get()).isEqualTo("/checklist");
    assertThat(keyHeader.get()).isEqualTo(KEY);
    Map<String, Object> sent = MAPPER.readValue(body.get(), new TypeReference<>() {});
    assertThat(sent).containsOnlyKeys("preSpecNo").containsEntry("preSpecNo", "R26BD00310745");
  }

  // 8
  @Test
  void 정상_응답은_네_칸으로_그대로_바뀐다() {
    // Given
    status = 200;

    // When
    AiChecklist result = client().checklist("R26BD00310745");

    // Then
    assertThat(result.sections())
        .containsExactly(
            new AiChecklist.Section("제출 서류", List.of("사업자등록증 [근거 1]")),
            new AiChecklist.Section("투입 인력", List.of()),
            new AiChecklist.Section("수행 실적", List.of("유사 실적 3건")));
    assertThat(result.citations()).containsExactly(new AiCitation(1, "규격서.pdf", "3쪽", null));
    assertThat(result.notice()).isEqualTo("참고용 안내");
    assertThat(result.docNotice()).isNull();
  }

  // 8
  @ParameterizedTest
  @CsvSource({"404,TARGET_NOT_FOUND,TARGET_NOT_FOUND", "500,AI_FAILED,AI_FAILED"})
  void 실패_응답은_AI_01_6_실패_코드로_바뀐다(int code, String bodyCode, AiErrorCode expected) {
    // Given
    status = code;
    responseBody = "{\"code\":\"" + bodyCode + "\"}";

    // When
    Throwable thrown = catchThrowable(() -> client().checklist("R26BD00310745"));

    // Then
    assertThat(thrown).isInstanceOf(AiCallException.class);
    assertThat(((AiCallException) thrown).code()).isEqualTo(expected);
  }
}
