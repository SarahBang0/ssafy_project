package com.ssafy.bidalarm.global.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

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
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;

class G2bLimitClientTest {

  private static final Path DIR = Path.of("..", "docs", "samples", "bid");
  private static final String REGION_SAMPLE =
      "getBidPblancListInfoPrtcptPsblRgn__20261016-day-p1.json";
  private static final String LICENSE_SAMPLE =
      "getBidPblancListInfoLicenseLimit__20261016-day-p1.json";
  private static final String ERROR_07_SAMPLE =
      "getBidPblancListInfoServc__error-07-range-31d.json";
  private static final String BGN = "202610160000";
  private static final String END = "202610162359";

  private RestClient.Builder builder;
  private MockRestServiceServer server;

  @BeforeEach
  void setUp() {
    builder = RestClient.builder();
    server = MockRestServiceServer.bindTo(builder).build();
  }

  private G2bLimitClient client(String key) {
    return new G2bLimitClient(builder, G2bClientProperties.defaults(), key);
  }

  private static String sample(String name) throws IOException {
    return Files.readString(DIR.resolve(name), StandardCharsets.UTF_8);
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

  private static Map<String, String> row(G2bLimitPage page, String bidNtceNo, String ord) {
    return page.items().stream()
        .filter(r -> bidNtceNo.equals(r.get("bidNtceNo")) && ord.equals(r.get("bidNtceOrd")))
        .findFirst()
        .orElseThrow(() -> new AssertionError("행 없음: " + bidNtceNo + "/" + ord));
  }

  // 1
  static Stream<Arguments> 오퍼레이션() {
    return Stream.of(
        Arguments.of("지역", "/getBidPblancListInfoPrtcptPsblRgn"),
        Arguments.of("면허", "/getBidPblancListInfoLicenseLimit"));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("오퍼레이션")
  void 요청은_정해진_경로와_파라미터를_갖고_서비스키는_한번만_인코딩된다(String op, String suffix) {
    // Given
    AtomicReference<URI> sent = new AtomicReference<>();
    server.expect(request -> sent.set(request.getURI())).andRespond(json(bodyWithItems("")));
    G2bLimitClient client = client("a+b/c=");

    // When
    if (op.equals("지역")) {
      client.fetchRegionPage(BGN, END, 2, 999);
    } else {
      client.fetchLicensePage(BGN, END, 2, 999);
    }

    // Then
    URI uri = sent.get();
    assertThat(uri.getPath()).isEqualTo("/1230000/ad/BidPublicInfoService" + suffix);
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
  void 지역_샘플을_읽으면_결과코드_건수_999행이_나오고_부산_행의_값이_맞다() throws IOException {
    // Given
    server.expect(request -> {}).andRespond(json(sample(REGION_SAMPLE)));

    // When
    G2bLimitPage page = client("key").fetchRegionPage(BGN, END, 1, 999);

    // Then
    assertThat(page.resultCode()).isEqualTo("00");
    assertThat(page.totalCount()).isEqualTo(1721);
    assertThat(page.items()).hasSize(999);
    Map<String, String> busan = row(page, "R26BK01773383", "000");
    assertThat(busan.get("lmtSno")).isEqualTo("1");
    assertThat(busan.get("prtcptPsblRgnNm")).isEqualTo("부산광역시");
  }

  // 3
  @Test
  void 면허_샘플을_읽으면_결과코드_건수_999행이_나오고_첫_제한의_값이_맞다() throws IOException {
    // Given
    server.expect(request -> {}).andRespond(json(sample(LICENSE_SAMPLE)));

    // When
    G2bLimitPage page = client("key").fetchLicensePage(BGN, END, 1, 999);

    // Then
    assertThat(page.resultCode()).isEqualTo("00");
    assertThat(page.totalCount()).isEqualTo(1639);
    assertThat(page.items()).hasSize(999);
    Map<String, String> first =
        page.items().stream()
            .filter(r -> "R26BK01773383".equals(r.get("bidNtceNo")))
            .findFirst()
            .orElseThrow();
    assertThat(first.get("lmtGrpNo")).isEqualTo("1");
    assertThat(first.get("lmtSno")).isEqualTo("1");
    assertThat(first.get("lcnsLmtNm")).isEqualTo("폐기물중간처분업(지정폐기물외 폐기물-소각전문)/1257");
    assertThat(first.get("permsnIndstrytyList")).isEqualTo("[폐기물종합처분업/1143]");
  }

  // 4
  @Test
  void 한행의_빈문자열과_null은_정제없이_그대로다() {
    // Given
    String item =
        "{\"bidNtceNo\":\"R26BK00000001\",\"bidNtceOrd\":\"000\",\"permsnIndstrytyList\":\"\","
            + "\"indstrytyMfrcFldList\":null,\"lcnsLmtNm\":\"가나다/1234\"}";
    server.expect(request -> {}).andRespond(json(bodyWithItems("\"items\":[" + item + "],")));

    // When
    Map<String, String> first = client("key").fetchLicensePage(BGN, END, 1, 10).items().get(0);

    // Then
    assertThat(first.get("permsnIndstrytyList")).isEqualTo("");
    assertThat(first).containsEntry("indstrytyMfrcFldList", null);
    assertThat(first.get("lcnsLmtNm")).isEqualTo("가나다/1234");
  }

  // 5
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
    assertThatThrownBy(() -> client("key").fetchLicensePage(BGN, END, 1, 10))
        .isInstanceOfSatisfying(
            G2bApiException.class,
            e -> {
              assertThat(e.getCode()).isEqualTo("22");
              assertThat(e.getMessage()).contains(msg);
            });
  }

  // 6
  @Test
  void ResponseError_샘플이면_코드_07_예외가_난다() throws IOException {
    // Given
    server.expect(request -> {}).andRespond(json(sample(ERROR_07_SAMPLE)));

    // When & Then
    assertThatThrownBy(() -> client("key").fetchRegionPage(BGN, END, 1, 10))
        .isInstanceOfSatisfying(
            G2bApiException.class, e -> assertThat(e.getCode()).isEqualTo("07"));
  }

  // 7
  @Test
  void 포털_XML_오류는_returnReasonCode_30으로_코드_있는_예외가_난다() {
    // Given
    String xml =
        "<OpenAPI_ServiceResponse><cmmMsgHeader><errMsg>SERVICE ERROR</errMsg>"
            + "<returnAuthMsg>SERVICE_KEY_IS_NOT_REGISTERED_ERROR.</returnAuthMsg>"
            + "<returnReasonCode>30</returnReasonCode></cmmMsgHeader></OpenAPI_ServiceResponse>";
    server.expect(request -> {}).andRespond(withSuccess(xml, MediaType.APPLICATION_XML));

    // When & Then
    assertThatThrownBy(() -> client("key").fetchRegionPage(BGN, END, 1, 10))
        .isInstanceOfSatisfying(
            G2bApiException.class, e -> assertThat(e.getCode()).isEqualTo("30"));
  }

  // 8
  static Stream<Arguments> 호출_실패() {
    return Stream.of(
        Arguments.of("HTTP 500", withServerError()),
        Arguments.of("타임아웃", timeout()),
        Arguments.of(
            "오류 메시지에 키가 든 URL",
            (ResponseCreator)
                request -> {
                  throw new IOException(
                      "failed: ?ServiceKey=SECRET-KEY-1%2B2%2F3%3D raw=SECRET-KEY-1+2/3=");
                }),
        Arguments.of("JSON 아닌 본문", withSuccess("not json", MediaType.TEXT_PLAIN)),
        Arguments.of("header 없음", json("{\"response\":{}}")),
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
    assertThatThrownBy(() -> client(key).fetchRegionPage(BGN, END, 1, 10))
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

  // 9
  @ParameterizedTest
  @ValueSource(strings = {"", "\"items\":[],", "\"items\":\"\",", "\"items\":null,"})
  void items가_없거나_비어_있으면_빈_목록이다(String itemsJson) {
    // Given
    server.expect(request -> {}).andRespond(json(bodyWithItems(itemsJson)));

    // When
    G2bLimitPage page = client("key").fetchLicensePage(BGN, END, 1, 10);

    // Then
    assertThat(page.items()).isEmpty();
  }

  // 9
  @Test
  void items가_객체_하나로_와도_한행_목록이다() {
    // Given
    String item = "{\"bidNtceNo\":\"R26BK00000001\",\"lmtSno\":\"1\"}";
    server.expect(request -> {}).andRespond(json(bodyWithItems("\"items\":" + item + ",")));

    // When
    G2bLimitPage page = client("key").fetchLicensePage(BGN, END, 1, 10);

    // Then
    assertThat(page.items()).hasSize(1);
    assertThat(page.items().get(0).get("bidNtceNo")).isEqualTo("R26BK00000001");
  }

  // 10 ①
  @ParameterizedTest(name = "{0}")
  @MethodSource("오퍼레이션")
  void 서비스키가_없으면_호출_전에_설정_예외가_나고_요청은_없다(String op, String suffix) {
    for (String key : new String[] {null, "", " "}) {
      // Given & When & Then
      assertThatThrownBy(
              () -> {
                G2bLimitClient c = client(key);
                if (op.equals("지역")) {
                  c.fetchRegionPage(BGN, END, 1, 10);
                } else {
                  c.fetchLicensePage(BGN, END, 1, 10);
                }
              })
          .isInstanceOf(G2bConfigException.class);
    }
    server.verify();
  }
}
