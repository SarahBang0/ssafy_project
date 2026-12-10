package com.ssafy.bidalarm.ai.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.domain.BidChangeNoteInput;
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

/** FR-AI-06.3 케이스 8·9. AI 서버는 JDK 가짜 HTTP 서버다. */
class AiClientChangeNoteTest {

  private static final String KEY = "KEY-SECRET-9f3a";
  private static final ObjectMapper MAPPER = new ObjectMapper();

  private HttpServer http;
  private final AtomicReference<String> method = new AtomicReference<>();
  private final AtomicReference<String> path = new AtomicReference<>();
  private final AtomicReference<String> keyHeader = new AtomicReference<>();
  private final AtomicReference<String> body = new AtomicReference<>();
  private volatile int status = 200;
  private volatile String responseBody = "{\"text\":\"해설\"}";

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

  private static BidChangeNoteInput input() {
    return new BidChangeNoteInput(
        List.of("입찰 마감이 2일 늦어짐: 2026-12-10 18:00 → 2026-12-12 18:00", "첨부 1개 추가됨"),
        List.of("과업지시서.hwp"));
  }

  // 8
  @Test
  void 요청은_POST_change_note에_공고번호_차수_facts_addedFiles를_싣고_글을_돌려받는다() throws IOException {
    // Given
    status = 200;

    // When
    AiChangeNote result = client().changeNote("R26BK001", "001", input());

    // Then
    assertThat(method.get()).isEqualTo("POST");
    assertThat(path.get()).isEqualTo("/change-note");
    assertThat(keyHeader.get()).isEqualTo(KEY);
    Map<String, Object> sent = MAPPER.readValue(body.get(), new TypeReference<>() {});
    assertThat(sent)
        .containsOnlyKeys("bidNo", "bidOrd", "facts", "addedFiles")
        .containsEntry("bidNo", "R26BK001")
        .containsEntry("bidOrd", "001")
        .containsEntry("facts", input().facts())
        .containsEntry("addedFiles", List.of("과업지시서.hwp"));
    assertThat(result.text()).isEqualTo("해설");
  }

  // 9
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {"500|{\"code\":\"DOC_UNAVAILABLE\"}|AI_UNAVAILABLE", "200|{\"text\":1}|AI_FAILED"})
  void 문서_없음_오류와_잘못된_text는_각각_AI_UNAVAILABLE_AI_FAILED로_바뀐다(
      int httpStatus, String response, AiErrorCode expected) {
    // Given
    status = httpStatus;
    responseBody = response;

    // When
    Throwable thrown = catchThrowable(() -> client().changeNote("R26BK001", "001", input()));

    // Then
    assertThat(thrown).isInstanceOf(AiCallException.class);
    assertThat(((AiCallException) thrown).code()).isEqualTo(expected);
  }
}
