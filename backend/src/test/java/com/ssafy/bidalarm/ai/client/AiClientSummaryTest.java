package com.ssafy.bidalarm.ai.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.bidalarm.bid.domain.BidSummaryInput;
import com.ssafy.bidalarm.bid.domain.BidSummaryInputStatus;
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

/** FR-AI-02.3 케이스 9·10. AI 서버는 JDK 가짜 HTTP 서버다. */
class AiClientSummaryTest {

  private static final String KEY = "KEY-SECRET-9f3a";
  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final String OK_BODY = "{\"lines\":[\"첫째 줄\",\"둘째 줄\",\"셋째 줄\"]}";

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

  private static BidSummaryInput input() {
    return new BidSummaryInput(
        BidSummaryInputStatus.READY,
        "지역 제한 없음 / 면허 제한 없음",
        "추정가격 120,000,000원",
        "120,000,000원",
        "적격심사제",
        "공고 2026-12-01 00:00 / 마감 2026-12-10 18:00",
        "2026-12-10 18:00");
  }

  // 9
  @Test
  void 요청은_POST_summary에_공고번호_차수_여섯_칸_본문을_싣고_세_줄을_돌려받는다() throws IOException {
    // Given
    status = 200;

    // When
    AiSummary result = client().summary("R26BK001", "000", input());

    // Then
    assertThat(method.get()).isEqualTo("POST");
    assertThat(path.get()).isEqualTo("/summary");
    assertThat(keyHeader.get()).isEqualTo(KEY);
    Map<String, Object> sent = MAPPER.readValue(body.get(), new TypeReference<>() {});
    assertThat(sent)
        .containsOnlyKeys("bidNo", "bidOrd", "fields")
        .containsEntry("bidNo", "R26BK001")
        .containsEntry("bidOrd", "000");
    @SuppressWarnings("unchecked")
    Map<String, Object> fields = (Map<String, Object>) sent.get("fields");
    assertThat(fields)
        .containsOnlyKeys(
            "qualification", "amount", "amountText", "evaluation", "schedule", "closeText")
        .containsEntry("qualification", "지역 제한 없음 / 면허 제한 없음")
        .containsEntry("amount", "추정가격 120,000,000원")
        .containsEntry("amountText", "120,000,000원")
        .containsEntry("evaluation", "적격심사제")
        .containsEntry("closeText", "2026-12-10 18:00");
    assertThat(result.lines()).isEqualTo(List.of("첫째 줄", "둘째 줄", "셋째 줄"));
  }

  // 9 (#1040 참고 1) 정정 차수도 받은 차수 그대로 실어 보낸다
  @Test
  void 정정_차수_001로_부르면_요청_본문의_bidOrd도_001이다() throws IOException {
    // Given
    status = 200;

    // When
    client().summary("R26BK001", "001", input());

    // Then
    Map<String, Object> sent = MAPPER.readValue(body.get(), new TypeReference<>() {});
    assertThat(sent).containsEntry("bidOrd", "001");
  }

  // 10
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "500|{\"code\":\"DOC_UNAVAILABLE\"}|AI_UNAVAILABLE",
        "200|{\"lines\":\"배열 아님\"}|AI_FAILED"
      })
  void 문서_없음_오류와_잘못된_lines는_각각_AI_UNAVAILABLE_AI_FAILED로_바뀐다(
      int httpStatus, String response, AiErrorCode expected) {
    // Given
    status = httpStatus;
    responseBody = response;

    // When
    Throwable thrown = catchThrowable(() -> client().summary("R26BK001", "000", input()));

    // Then
    assertThat(thrown).isInstanceOf(AiCallException.class);
    assertThat(((AiCallException) thrown).code()).isEqualTo(expected);
  }
}
