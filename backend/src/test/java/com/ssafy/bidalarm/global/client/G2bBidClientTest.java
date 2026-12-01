package com.ssafy.bidalarm.global.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;

class G2bBidClientTest {

  private static final Path SAMPLE =
      Path.of("..", "docs", "samples", "bid", "getBidPblancListInfoServc__20261016-day.json");
  private static final String BGN = "202610160000";
  private static final String END = "202610162359";
  private static final ObjectMapper MAPPER = new ObjectMapper();

  private RestClient.Builder builder;
  private MockRestServiceServer server;

  @BeforeEach
  void setUp() {
    builder = RestClient.builder();
    server = MockRestServiceServer.bindTo(builder).build();
  }

  private G2bBidClient client(String key) {
    return new G2bBidClient(builder, G2bClientProperties.defaults(), key);
  }

  private static String sample() throws IOException {
    return Files.readString(SAMPLE, StandardCharsets.UTF_8);
  }

  private static ResponseCreator json(String body) {
    return withSuccess(body, MediaType.APPLICATION_JSON);
  }

  private static ResponseCreator timeout() {
    return request -> {
      throw new SocketTimeoutException("Read timed out");
    };
  }

  private static String bodyWithItems(String itemsJson) {
    return "{\"response\":{\"header\":{\"resultCode\":\"00\",\"resultMsg\":\"정상\"},"
        + "\"body\":{"
        + itemsJson
        + "\"numOfRows\":10,\"pageNo\":1,\"totalCount\":0}}}";
  }

  // 1
  @Test
  void 요청은_정해진_경로와_파라미터를_갖고_서비스키는_한번만_인코딩된다() {
    // Given
    AtomicReference<URI> sent = new AtomicReference<>();
    server.expect(request -> sent.set(request.getURI())).andRespond(json(bodyWithItems("")));

    // When
    client("ab+c/d=e").fetchPage(BGN, END, 1, 10);

    // Then
    URI uri = sent.get();
    assertThat(uri.getPath())
        .isEqualTo("/1230000/ad/BidPublicInfoService/getBidPblancListInfoServc");
    Map<String, String> params = new LinkedHashMap<>();
    for (String pair : uri.getRawQuery().split("&")) {
      String[] kv = pair.split("=", 2);
      params.put(kv[0], kv[1]);
    }
    assertThat(params)
        .containsEntry("inqryDiv", "1")
        .containsEntry("type", "json")
        .containsEntry("numOfRows", "10")
        .containsEntry("pageNo", "1")
        .containsEntry("inqryBgnDt", BGN)
        .containsEntry("inqryEndDt", END)
        .containsEntry("ServiceKey", "ab%2Bc%2Fd%3De");
    assertThat(uri.getRawQuery()).doesNotContain("%25");
  }

  // 2
  @Test
  void 샘플_응답을_읽으면_결과코드_건수_쪽정보_공고10건이_나온다() throws IOException {
    // Given
    server.expect(request -> {}).andRespond(json(sample()));

    // When
    G2bBidPage page = client("key").fetchPage(BGN, END, 1, 10);

    // Then
    assertThat(page.resultCode()).isEqualTo("00");
    assertThat(page.totalCount()).isEqualTo(557);
    assertThat(page.pageNo()).isEqualTo(1);
    assertThat(page.numOfRows()).isEqualTo(10);
    assertThat(page.items()).hasSize(10);
    assertThat(page.items().get(0).bidNtceNo()).isEqualTo("R26BK01774551");
    assertThat(page.items().get(0).bidNtceOrd()).isEqualTo("000");
  }

  // 3
  @Test
  void 공고_한건은_필드를_받은_그대로_담고_원문_JSON을_보존한다() throws IOException {
    // Given
    String sample = sample();
    JsonNode firstItem = MAPPER.readTree(sample).at("/response/body/items/0");
    server.expect(request -> {}).andRespond(json(sample));

    // When
    G2bBidNotice first = client("key").fetchPage(BGN, END, 1, 10).items().get(0);

    // Then
    assertThat(first.fields()).hasSize(114);
    assertThat(first.fields().get("bidClseDt")).isEqualTo("");
    assertThat(first.fields().get("asignBdgtAmt")).isEqualTo("99000000");
    Map<String, String> expected = new LinkedHashMap<>();
    firstItem.fields().forEachRemaining(e -> expected.put(e.getKey(), e.getValue().asText()));
    assertThat(first.fields()).containsExactlyInAnyOrderEntriesOf(expected);
    assertThat(MAPPER.readTree(first.rawJson())).isEqualTo(firstItem);
  }

  // 4
  @ParameterizedTest
  @ValueSource(strings = {"07", "22"})
  void 본문_resultCode가_00이_아니면_코드와_메시지를_담은_예외가_난다(String code) {
    // Given
    String msg = "에러메시지-" + code;
    server
        .expect(request -> {})
        .andRespond(
            json(
                "{\"response\":{\"header\":{\"resultCode\":\""
                    + code
                    + "\",\"resultMsg\":\""
                    + msg
                    + "\"}}}"));

    // When & Then
    assertThatThrownBy(() -> client("key").fetchPage(BGN, END, 1, 10))
        .isInstanceOfSatisfying(
            G2bApiException.class,
            e -> {
              assertThat(e.getCode()).isEqualTo(code);
              assertThat(e.getMessage()).contains(msg);
              assertThat(e.isQuotaExceeded()).isEqualTo("22".equals(code));
            });
  }

  // BUG-169
  @Test
  void 오류_응답의_맨_바깥이_ResponseError여도_코드와_메시지를_담은_예외가_난다() throws IOException {
    // Given
    String body =
        Files.readString(
            Path.of(
                "..",
                "docs",
                "samples",
                "bid",
                "getBidPblancListInfoServc__error-07-range-31d.json"),
            StandardCharsets.UTF_8);
    server.expect(request -> {}).andRespond(json(body));

    // When & Then
    assertThatThrownBy(() -> client("key").fetchPage(BGN, END, 1, 10))
        .isInstanceOfSatisfying(
            G2bApiException.class,
            e -> {
              assertThat(e.getCode()).isEqualTo("07");
              assertThat(e.getMessage()).contains("입력범위값 초과 에러");
              assertThat(e.isQuotaExceeded()).isFalse();
            });
  }

  // BUG-169
  @Test
  void ResponseError_모양으로_22가_오면_한도_초과로_구분된다() {
    // Given
    // 22가 이 모양으로 오는지는 확인 필요 (DATA.md), 07 실측 모양을 따른 가정
    server
        .expect(request -> {})
        .andRespond(
            json(
                "{\"nkoneps.com.response.ResponseError\":{\"header\":{\"resultCode\":\"22\","
                    + "\"resultMsg\":\"LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS_ERROR\"}}}"));

    // When & Then
    assertThatThrownBy(() -> client("key").fetchPage(BGN, END, 1, 10))
        .isInstanceOfSatisfying(
            G2bApiException.class,
            e -> {
              assertThat(e.getCode()).isEqualTo("22");
              assertThat(e.isQuotaExceeded()).isTrue();
            });
  }

  // 5
  @ParameterizedTest
  @ValueSource(strings = {"22", "30"})
  void 포털_XML_오류는_returnReasonCode로_코드_있는_예외가_난다(String code) {
    // Given
    String xml =
        "<OpenAPI_ServiceResponse><cmmMsgHeader><errMsg>SERVICE ERROR</errMsg>"
            + "<returnAuthMsg>LIMITED NUMBER OF SERVICE REQUESTS EXCEEDS ERROR.</returnAuthMsg>"
            + "<returnReasonCode>"
            + code
            + "</returnReasonCode></cmmMsgHeader></OpenAPI_ServiceResponse>";
    server.expect(request -> {}).andRespond(withSuccess(xml, MediaType.APPLICATION_XML));

    // When & Then
    assertThatThrownBy(() -> client("key").fetchPage(BGN, END, 1, 10))
        .isInstanceOfSatisfying(
            G2bApiException.class,
            e -> {
              assertThat(e.getCode()).isEqualTo(code);
              assertThat(e.isQuotaExceeded()).isEqualTo("22".equals(code));
            });
  }

  // 6
  static Stream<Arguments> 코드_없는_호출_실패() {
    return Stream.of(
        Arguments.of("HTTP 500", withServerError()),
        Arguments.of("타임아웃", timeout()),
        Arguments.of(
            "HTML 본문", withSuccess("<html><body>error</body></html>", MediaType.TEXT_HTML)),
        Arguments.of("header 없음", json("{\"response\":{\"body\":{\"totalCount\":0}}}")),
        Arguments.of(
            "body 없음",
            json("{\"response\":{\"header\":{\"resultCode\":\"00\",\"resultMsg\":\"정상\"}}}")));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("코드_없는_호출_실패")
  void 호출이_실패하거나_응답_모양이_틀리면_코드_없는_호출_예외가_난다(String name, ResponseCreator response) {
    // Given
    server.expect(request -> {}).andRespond(response);

    // When & Then
    assertThatThrownBy(() -> client("key").fetchPage(BGN, END, 1, 10))
        .isInstanceOf(G2bCallException.class)
        .isNotInstanceOf(G2bApiException.class);
  }

  // 7
  @ParameterizedTest
  @ValueSource(strings = {"", "\"items\":[],", "\"items\":\"\",", "\"items\":null,"})
  void items가_없거나_비어_있으면_빈_목록이다(String itemsJson) {
    // Given
    server.expect(request -> {}).andRespond(json(bodyWithItems(itemsJson)));

    // When
    G2bBidPage page = client("key").fetchPage(BGN, END, 1, 10);

    // Then
    assertThat(page.totalCount()).isZero();
    assertThat(page.items()).isEmpty();
  }

  // 8
  @Test
  void items가_객체_하나로_와도_한건_목록이다() {
    // Given
    String item = "{\"bidNtceNo\":\"R26BK00000001\",\"bidNtceOrd\":\"001\",\"bidNtceNm\":\"공고\"}";
    server.expect(request -> {}).andRespond(json(bodyWithItems("\"items\":" + item + ",")));

    // When
    G2bBidPage page = client("key").fetchPage(BGN, END, 1, 10);

    // Then
    assertThat(page.items()).hasSize(1);
    assertThat(page.items().get(0).bidNtceNo()).isEqualTo("R26BK00000001");
    assertThat(page.items().get(0).bidNtceOrd()).isEqualTo("001");
  }

  // 9 (생성 시점이든 호출 시점이든 호출 전에만 설정 예외가 나면 된다)
  @ParameterizedTest
  @NullAndEmptySource
  void 서비스키가_없거나_비어_있으면_호출_전에_설정_예외가_나고_요청은_없다(String key) {
    // Given & When & Then
    assertThatThrownBy(() -> client(key).fetchPage(BGN, END, 1, 10))
        .isInstanceOf(G2bConfigException.class);
    server.verify();
  }

  // 10
  static Stream<Arguments> 키가_새면_안_되는_실패() {
    return Stream.of(Arguments.of("HTTP 500", withServerError()), Arguments.of("타임아웃", timeout()));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("키가_새면_안_되는_실패")
  void 호출이_실패해도_예외_메시지와_원인에_서비스키가_없다(String name, ResponseCreator response) {
    // Given
    String key = "SECRET-KEY-123";
    server.expect(request -> {}).andRespond(response);

    // When & Then
    assertThatThrownBy(() -> client(key).fetchPage(BGN, END, 1, 10))
        .isInstanceOf(G2bCallException.class)
        .satisfies(
            e -> {
              for (Throwable t = e; t != null; t = (t.getCause() == t ? null : t.getCause())) {
                assertThat(String.valueOf(t.getMessage())).doesNotContain("SECRET-KEY");
              }
            });
  }
}
