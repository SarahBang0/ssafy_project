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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** FR-BID-06.8 케이스 1·2. AI 서버는 JDK 가짜 HTTP 서버다. */
class AiClientQualificationTest {

  private static final String KEY = "KEY-SECRET-9f3a";
  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final String OK_BODY =
      "{\"items\":["
          + "{\"name\":\"직접생산 확인\",\"requirement\":\"직접생산확인증명서 보유\","
          + "\"companyValue\":\"직접생산 예\",\"status\":\"MET\",\"citations\":[1]},"
          + "{\"name\":\"기업 규모\",\"requirement\":\"중소기업\","
          + "\"companyValue\":null,\"status\":\"UNKNOWN\",\"citations\":[]}],"
          + "\"citations\":[{\"n\":1,\"title\":\"공고문.pdf\",\"location\":\"2쪽\",\"url\":null}],"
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

  private static Map<String, Object> profile() {
    Map<String, Object> profile = new LinkedHashMap<>();
    profile.put("scale", "SME");
    profile.put("directProduction", true);
    profile.put("directProductionItems", "컴퓨터");
    profile.put("region", "부산광역시");
    profile.put("licenses", List.of(Map.of("code", "1468", "name", "소프트웨어사업자")));
    profile.put("industry", "소프트웨어 개발");
    return profile;
  }

  private static Map<String, Object> serverJudgement() {
    Map<String, Object> judgement = new LinkedHashMap<>();
    judgement.put("region", Map.of("status", "MET"));
    judgement.put("license", Map.of("status", "UNKNOWN"));
    return judgement;
  }

  // 1
  @Test
  void 요청은_POST_qualification에_키_헤더와_세_칸_본문을_싣는다() throws IOException {
    // Given
    status = 200;

    // When
    Throwable thrown =
        catchThrowable(() -> client().qualification("R26BK001", profile(), serverJudgement()));

    // Then
    assertThat(thrown).isNull();
    assertThat(method.get()).isEqualTo("POST");
    assertThat(path.get()).isEqualTo("/qualification");
    assertThat(keyHeader.get()).isEqualTo(KEY);
    Map<String, Object> sent = MAPPER.readValue(body.get(), new TypeReference<>() {});
    assertThat(sent)
        .containsOnlyKeys("bidNo", "profile", "serverJudgement")
        .containsEntry("bidNo", "R26BK001");
  }

  // 1
  @Test
  void 정상_응답은_네_칸으로_그대로_바뀐다() {
    // Given
    status = 200;

    // When
    AiQualification result = client().qualification("R26BK001", profile(), serverJudgement());

    // Then
    assertThat(result.items())
        .containsExactly(
            new AiQualification.Item("직접생산 확인", "직접생산확인증명서 보유", "직접생산 예", "MET", List.of(1)),
            new AiQualification.Item("기업 규모", "중소기업", null, "UNKNOWN", List.of()));
    assertThat(result.citations()).containsExactly(new AiCitation(1, "공고문.pdf", "2쪽", null));
    assertThat(result.notice()).isEqualTo("참고용 안내");
    assertThat(result.docNotice()).isNull();
  }

  // 2
  @Test
  void 응답에_items가_없으면_AI_FAILED다() {
    // Given
    status = 200;
    responseBody = "{\"citations\":[],\"notice\":null,\"docNotice\":null}";

    // When
    Throwable thrown =
        catchThrowable(() -> client().qualification("R26BK001", profile(), serverJudgement()));

    // Then
    assertThat(thrown).isInstanceOf(AiCallException.class);
    assertThat(((AiCallException) thrown).code()).isEqualTo(AiErrorCode.AI_FAILED);
  }

  // 2
  @Test
  void 서버_오류_500은_AI_FAILED다() {
    // Given
    status = 500;
    responseBody = "{\"code\":\"AI_FAILED\"}";

    // When
    Throwable thrown =
        catchThrowable(() -> client().qualification("R26BK001", profile(), serverJudgement()));

    // Then
    assertThat(thrown).isInstanceOf(AiCallException.class);
    assertThat(((AiCallException) thrown).code()).isEqualTo(AiErrorCode.AI_FAILED);
  }
}
