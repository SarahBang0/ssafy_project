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

class G2bPreSpecClientTest {

  private static final Path DIR = Path.of("..", "docs", "samples", "prespec");
  private static final String PREFIX = "getPublicPrcureThngInfoServc__";
  private static final String BGN = "202611251400";
  private static final String END = "202612021400";
  private static final ObjectMapper MAPPER = new ObjectMapper();

  private RestClient.Builder builder;
  private MockRestServiceServer server;

  @BeforeEach
  void setUp() {
    builder = RestClient.builder();
    server = MockRestServiceServer.bindTo(builder).build();
  }

  private G2bPreSpecClient client(String key) {
    return new G2bPreSpecClient(builder, G2bPreSpecClient.DEFAULT_BASE_URL, key);
  }

  private static String sample(String name) throws IOException {
    return Files.readString(DIR.resolve(PREFIX + name), StandardCharsets.UTF_8);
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
    client("a+b/c=").fetchPage(BGN, END, 2, 999);

    // Then
    URI uri = sent.get();
    assertThat(uri.getPath())
        .isEqualTo("/1230000/ao/HrcspSsstndrdInfoService/getPublicPrcureThngInfoServc");
    Map<String, String> params = new LinkedHashMap<>();
    for (String pair : uri.getRawQuery().split("&")) {
      String[] kv = pair.split("=", 2);
      params.put(kv[0], kv[1]);
    }
    assertThat(params)
        .containsEntry("type", "json")
        .containsEntry("inqryDiv", "1")
        .containsEntry("numOfRows", "999")
        .containsEntry("pageNo", "2")
        .containsEntry("inqryBgnDt", BGN)
        .containsEntry("inqryEndDt", END)
        .containsEntry("ServiceKey", "a%2Bb%2Fc%3D");
    assertThat(uri.getRawQuery()).doesNotContain("%25");
  }

  // 2
  @Test
  void 샘플_응답을_읽으면_결과코드_건수_쪽정보_사전규격10건이_나온다() throws IOException {
    // Given
    server.expect(request -> {}).andRespond(json(sample("20260907-day.json")));

    // When
    G2bPreSpecPage page = client("key").fetchPage(BGN, END, 1, 10);

    // Then
    assertThat(page.resultCode()).isEqualTo("00");
    assertThat(page.totalCount()).isEqualTo(241);
    assertThat(page.pageNo()).isEqualTo(1);
    assertThat(page.numOfRows()).isEqualTo(10);
    assertThat(page.items()).hasSize(10);
    assertThat(page.items().get(0).bfSpecRgstNo()).isEqualTo("R26BD00271675");
  }

  // 2 (999건 샘플)
  @Test
  void 한쪽_999건_샘플도_예외없이_241건이_나온다() throws IOException {
    // Given
    server.expect(request -> {}).andRespond(json(sample("20260907-day-999.json")));

    // When
    G2bPreSpecPage page = client("key").fetchPage(BGN, END, 1, 999);

    // Then
    assertThat(page.items()).hasSize(241);
  }

  // 3
  @Test
  void 한건의_빈문자열과_null은_정제없이_그대로이고_원문_JSON을_보존한다() throws IOException {
    // Given
    String itemJson =
        "{\"bfSpecRgstNo\":\"R26BD00000001\",\"chgDt\":\"\",\"rlDminsttNm\":null,"
            + "\"prdctClsfcNoNm\":\"소프트웨어\"}";
    JsonNode input = MAPPER.readTree(itemJson);
    server.expect(request -> {}).andRespond(json(bodyWithItems("\"items\":[" + itemJson + "],")));

    // When
    G2bPreSpec first = client("key").fetchPage(BGN, END, 1, 10).items().get(0);

    // Then
    assertThat(first.fields().get("chgDt")).isEqualTo("");
    assertThat(first.fields()).containsEntry("rlDminsttNm", null);
    assertThat(first.fields().get("prdctClsfcNoNm")).isEqualTo("소프트웨어");
    assertThat(MAPPER.readTree(first.rawJson())).isEqualTo(input);
  }

  // 4
  @Test
  void 본문_resultCode가_22이고_body가_없으면_코드와_메시지를_담은_예외가_난다() {
    // Given
    String msg = "LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS_ERROR";
    server
        .expect(request -> {})
        .andRespond(
            json(
                "{\"response\":{\"header\":{\"resultCode\":\"22\",\"resultMsg\":\""
                    + msg
                    + "\"}}}"));

    // When & Then
    assertThatThrownBy(() -> client("key").fetchPage(BGN, END, 1, 10))
        .isInstanceOfSatisfying(
            G2bApiException.class,
            e -> {
              assertThat(e.getCode()).isEqualTo("22");
              assertThat(e.getMessage()).contains(msg);
            });
  }

  // 5
  @Test
  void ResponseError_샘플이면_코드_08_예외가_난다() throws IOException {
    // Given
    server.expect(request -> {}).andRespond(json(sample("inqryDiv2-20260921-day.json")));

    // When & Then
    assertThatThrownBy(() -> client("key").fetchPage(BGN, END, 1, 10))
        .isInstanceOfSatisfying(
            G2bApiException.class, e -> assertThat(e.getCode()).isEqualTo("08"));
  }

  // 6
  @Test
  void 포털_XML_오류는_returnReasonCode_30으로_코드_있는_예외가_난다() {
    // Given
    String xml =
        "<OpenAPI_ServiceResponse><cmmMsgHeader><errMsg>SERVICE ERROR</errMsg>"
            + "<returnAuthMsg>SERVICE_KEY_IS_NOT_REGISTERED_ERROR.</returnAuthMsg>"
            + "<returnReasonCode>30</returnReasonCode></cmmMsgHeader></OpenAPI_ServiceResponse>";
    server.expect(request -> {}).andRespond(withSuccess(xml, MediaType.APPLICATION_XML));

    // When & Then
    assertThatThrownBy(() -> client("key").fetchPage(BGN, END, 1, 10))
        .isInstanceOfSatisfying(
            G2bApiException.class, e -> assertThat(e.getCode()).isEqualTo("30"));
  }

  // 7
  static Stream<Arguments> 호출_실패() {
    return Stream.of(
        Arguments.of("HTTP 500", withServerError()),
        Arguments.of("타임아웃", timeout()),
        Arguments.of("JSON 아닌 본문", withSuccess("not json", MediaType.TEXT_PLAIN)),
        Arguments.of(
            "00인데 body 없음",
            json("{\"response\":{\"header\":{\"resultCode\":\"00\",\"resultMsg\":\"정상\"}}}")));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("호출_실패")
  void 호출이_실패하면_호출_예외가_나고_메시지와_원인에_서비스키가_없다(String name, ResponseCreator response) {
    // Given
    String key = "SECRET-KEY-1+2/3=";
    server.expect(request -> {}).andRespond(response);

    // When & Then
    assertThatThrownBy(() -> client(key).fetchPage(BGN, END, 1, 10))
        .isInstanceOf(G2bCallException.class)
        .isNotInstanceOf(G2bApiException.class)
        .satisfies(
            e -> {
              for (Throwable t = e; t != null; t = (t.getCause() == t ? null : t.getCause())) {
                String msg = String.valueOf(t.getMessage());
                assertThat(msg).doesNotContain("SECRET-KEY");
                assertThat(msg).doesNotContain("SECRET-KEY-1%2B2%2F3%3D");
              }
            });
  }

  // 8
  @ParameterizedTest
  @ValueSource(strings = {"", "\"items\":[],", "\"items\":\"\",", "\"items\":null,"})
  void items가_없거나_비어_있으면_빈_목록이다(String itemsJson) {
    // Given
    server.expect(request -> {}).andRespond(json(bodyWithItems(itemsJson)));

    // When
    G2bPreSpecPage page = client("key").fetchPage(BGN, END, 1, 10);

    // Then
    assertThat(page.items()).isEmpty();
  }

  // 8
  @Test
  void items가_객체_하나로_와도_한건_목록이다() {
    // Given
    String item = "{\"bfSpecRgstNo\":\"R26BD00000001\",\"prdctClsfcNoNm\":\"소프트웨어\"}";
    server.expect(request -> {}).andRespond(json(bodyWithItems("\"items\":" + item + ",")));

    // When
    G2bPreSpecPage page = client("key").fetchPage(BGN, END, 1, 10);

    // Then
    assertThat(page.items()).hasSize(1);
    assertThat(page.items().get(0).bfSpecRgstNo()).isEqualTo("R26BD00000001");
  }

  // 9
  @ParameterizedTest
  @NullAndEmptySource
  void 서비스키가_없거나_비어_있으면_호출_전에_설정_예외가_나고_요청은_없다(String key) {
    // Given & When & Then
    assertThatThrownBy(() -> client(key).fetchPage(BGN, END, 1, 10))
        .isInstanceOf(G2bConfigException.class);
    server.verify();
  }
}
