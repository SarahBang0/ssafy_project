package com.ssafy.bidalarm.global.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;

class G2bAwardClientTest {

  private static final Path DIR = Path.of("..", "docs", "samples", "scsbid");
  private static final String PREFIX = "getOpengResultListInfoOpengCompt__20261211-";
  private static final String GENERAL = "R26BK01743600";

  private RestClient.Builder builder;
  private MockRestServiceServer server;

  @BeforeEach
  void setUp() {
    builder = RestClient.builder();
    server = MockRestServiceServer.bindTo(builder).build();
  }

  private G2bAwardClient client(String key) {
    return new G2bAwardClient(builder, G2bAwardClient.DEFAULT_BASE_URL, key);
  }

  private static String sample(String name) throws IOException {
    return Files.readString(DIR.resolve(PREFIX + name), StandardCharsets.UTF_8);
  }

  private static ResponseCreator json(String body) {
    return withSuccess(body, MediaType.APPLICATION_JSON);
  }

  private static String page(int totalCount, int pageNo, List<String> itemJsons) {
    return "{\"response\":{\"header\":{\"resultCode\":\"00\",\"resultMsg\":\"정상\"},"
        + "\"body\":{\"items\":["
        + String.join(",", itemJsons)
        + "],\"numOfRows\":100,\"pageNo\":"
        + pageNo
        + ",\"totalCount\":"
        + totalCount
        + "}}}";
  }

  private static String item(String biznoJsonValue) {
    return "{\"bidNtceNo\":\"" + GENERAL + "\",\"prcbdrBizno\":" + biznoJsonValue + "}";
  }

  private static String quoted(String v) {
    return "\"" + v + "\"";
  }

  // 1
  @Test
  void 일반_공고_샘플이면_투찰_업체_번호_6개가_샘플_순서대로_나온다() throws IOException {
    // Given
    server.expect(request -> {}).andRespond(json(sample("R26BK01743600-general.json")));

    // When
    List<String> biznos = client("key").fetchBidderBiznos(GENERAL);

    // Then
    assertThat(biznos).hasSize(6);
    assertThat(biznos.get(0)).isEqualTo("3058157751");
  }

  // 2
  @Test
  void 협상_공고_샘플이면_투찰_업체_번호_3개가_나온다() throws IOException {
    // Given
    server.expect(request -> {}).andRespond(json(sample("R26BK01414947-negotiation.json")));

    // When
    List<String> biznos = client("key").fetchBidderBiznos("R26BK01414947");

    // Then
    assertThat(biznos).hasSize(3);
  }

  // 3
  @Test
  void 결과가_없는_공고는_예외_없이_빈_목록이다() throws IOException {
    // Given
    server.expect(request -> {}).andRespond(json(sample("no-result.json")));

    // When
    List<String> biznos = client("key").fetchBidderBiznos("R26BK99999999");

    // Then
    assertThat(biznos).isEmpty();
  }

  // 4
  @Test
  void 하이픈은_지우고_빈값_null_9자리_글자_섞인_번호는_뺀다() {
    // Given
    List<String> items =
        List.of(
            item(quoted("123-45-67890")),
            item(quoted("")),
            item("null"),
            item(quoted("123456789")),
            item(quoted("12345abc90")));
    server.expect(request -> {}).andRespond(json(page(5, 1, items)));

    // When
    List<String> biznos = client("key").fetchBidderBiznos(GENERAL);

    // Then
    assertThat(biznos).containsExactly("1234567890");
  }

  // 5
  @Test
  void 같은_번호가_두_행이면_한_번만_담는다() {
    // Given
    List<String> items =
        List.of(item(quoted("1111111111")), item(quoted("2222222222")), item(quoted("1111111111")));
    server.expect(request -> {}).andRespond(json(page(3, 1, items)));

    // When
    List<String> biznos = client("key").fetchBidderBiznos(GENERAL);

    // Then
    assertThat(biznos).containsExactly("1111111111", "2222222222");
  }

  // 6
  @Test
  void totalCount가_150이면_두_쪽을_불러_합쳐_돌려준다() {
    // Given
    List<String> first = new ArrayList<>();
    List<String> second = new ArrayList<>();
    for (int i = 0; i < 150; i++) {
      String item = item(quoted(String.format("%010d", 1000000000L + i)));
      (i < 100 ? first : second).add(item);
    }
    List<String> pageNos = new ArrayList<>();
    server
        .expect(request -> pageNos.add(request.getURI().getRawQuery()))
        .andRespond(json(page(150, 1, first)));
    server
        .expect(request -> pageNos.add(request.getURI().getRawQuery()))
        .andRespond(json(page(150, 2, second)));

    // When
    List<String> biznos = client("key").fetchBidderBiznos(GENERAL);

    // Then
    assertThat(biznos).hasSize(150);
    assertThat(pageNos).hasSize(2);
    assertThat(pageNos.get(0)).contains("pageNo=1");
    assertThat(pageNos.get(1)).contains("pageNo=2");
    server.verify();
  }

  // 7
  @Test
  void 요청은_낙찰_서비스_주소와_정해진_파라미터를_갖는다() {
    // Given
    AtomicReference<URI> sent = new AtomicReference<>();
    server.expect(request -> sent.set(request.getURI())).andRespond(json(page(0, 1, List.of())));

    // When
    client("a+b/c=").fetchBidderBiznos(GENERAL);

    // Then
    URI uri = sent.get();
    assertThat(uri.getPath())
        .isEqualTo("/1230000/as/ScsbidInfoService/getOpengResultListInfoOpengCompt");
    Map<String, String> params = new LinkedHashMap<>();
    for (String pair : uri.getRawQuery().split("&")) {
      String[] kv = pair.split("=", 2);
      params.put(kv[0], kv[1]);
    }
    assertThat(params)
        .containsEntry("bidNtceNo", GENERAL)
        .containsEntry("type", "json")
        .containsEntry("numOfRows", "100")
        .containsEntry("ServiceKey", "a%2Bb%2Fc%3D");
  }

  // 8
  @Test
  void HTTP_500이면_호출_예외가_나고_메시지와_원인에_서비스키가_없다() {
    // Given
    server.expect(request -> {}).andRespond(withServerError());

    // When & Then
    assertThatThrownBy(() -> client("SECRET-KEY-1+2/3=").fetchBidderBiznos(GENERAL))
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

  // 8 (#1502 리뷰 참고: 주소·키가 메시지에 드는 I/O 오류에서도 키를 가린다)
  @Test
  void 연결_오류_메시지에_주소가_들어도_예외_메시지와_원인에_서비스키가_없다() {
    // Given
    server.expect(request -> {}).andRespond(withException(new IOException("connection reset")));

    // When & Then
    assertThatThrownBy(() -> client("SECRET-KEY-1+2/3=").fetchBidderBiznos(GENERAL))
        .isInstanceOf(G2bCallException.class)
        .satisfies(
            e -> {
              for (Throwable t = e; t != null; t = (t.getCause() == t ? null : t.getCause())) {
                String msg = String.valueOf(t.getMessage());
                assertThat(msg).doesNotContain("SECRET-KEY");
                assertThat(msg).doesNotContain("SECRET-KEY-1%2B2%2F3%3D");
              }
            });
  }

  // 2 (#1502 리뷰 참고: 한 행이면 items가 배열이 아니라 객체로 올 수 있다)
  @Test
  void items가_객체_하나로_오면_그_번호_하나를_담는다() {
    // Given
    String body =
        "{\"response\":{\"header\":{\"resultCode\":\"00\",\"resultMsg\":\"정상\"},"
            + "\"body\":{\"items\":"
            + item(quoted("123-45-67890"))
            + ",\"numOfRows\":100,\"pageNo\":1,\"totalCount\":1}}}";
    server.expect(request -> {}).andRespond(json(body));

    // When
    List<String> biznos = client("KEY").fetchBidderBiznos(GENERAL);

    // Then
    assertThat(biznos).containsExactly("1234567890");
  }

  // 9
  @Test
  void 본문_resultCode가_22이면_코드를_담은_API_예외가_난다() {
    // Given
    server
        .expect(request -> {})
        .andRespond(
            json(
                "{\"response\":{\"header\":{\"resultCode\":\"22\","
                    + "\"resultMsg\":\"LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS_ERROR\"}}}"));

    // When & Then
    assertThatThrownBy(() -> client("key").fetchBidderBiznos(GENERAL))
        .isInstanceOfSatisfying(
            G2bApiException.class, e -> assertThat(e.getCode()).isEqualTo("22"));
  }

  // 10
  @ParameterizedTest
  @NullAndEmptySource
  void 서비스키가_없거나_비어_있으면_호출_전에_설정_예외가_나고_요청은_없다(String key) {
    // Given & When & Then
    assertThatThrownBy(() -> client(key).fetchBidderBiznos(GENERAL))
        .isInstanceOf(G2bConfigException.class);
    server.verify();
  }

  // 11
  @Test
  void JSON이_아닌_본문이면_호출_예외가_난다() {
    // Given
    server.expect(request -> {}).andRespond(withSuccess("not json", MediaType.TEXT_PLAIN));

    // When & Then
    assertThatThrownBy(() -> client("key").fetchBidderBiznos(GENERAL))
        .isInstanceOf(G2bCallException.class)
        .isNotInstanceOf(G2bApiException.class);
  }

  // ===== FR-BID-07.1 개찰결과 줄 (fetchOpeningRows) =====

  private static String openingItem(String fields) {
    return "{\"bidNtceNo\":\"" + GENERAL + "\"" + fields + "}";
  }

  private static String rankItem(int i) {
    return openingItem(",\"opengRank\":\"" + (i + 1) + "\",\"prcbdrNm\":\"업체" + i + "\"");
  }

  // 1
  @Test
  void 일반_공고_샘플이면_개찰결과_6줄이_샘플_순서대로_나오고_첫_줄_값이_글자_그대로다() throws IOException {
    // Given
    server.expect(request -> {}).andRespond(json(sample("R26BK01743600-general.json")));

    // When
    List<G2bOpeningRow> rows = client("key").fetchOpeningRows(GENERAL);

    // Then
    assertThat(rows).hasSize(6);
    assertThat(rows)
        .extracting(G2bOpeningRow::companyName)
        .containsExactly(
            "동우바이오(주)", "(주)그린월드", "주식회사 삼미환경", "주식회사 케이비아이울트라", "주식회사 청림", "주식회사 그린웨이");
    assertThat(rows.get(0))
        .isEqualTo(
            new G2bOpeningRow(
                "1", "동우바이오(주)", "3058157751", "154100", "88.201", "정상", "000", "000"));
  }

  // 2
  @Test
  void 일반_공고_6번째_줄은_순위가_빈_문자열이고_비고가_낙찰하한선_미달로_남는다() throws IOException {
    // Given
    server.expect(request -> {}).andRespond(json(sample("R26BK01743600-general.json")));

    // When
    G2bOpeningRow row = client("key").fetchOpeningRows(GENERAL).get(5);

    // Then
    assertThat(row.rank()).isEqualTo("");
    assertThat(row.companyName()).isEqualTo("주식회사 그린웨이");
    assertThat(row.remark()).isEqualTo("낙찰하한선 미달");
  }

  // 3
  @Test
  void 협상_공고_샘플이면_3줄이고_투찰률이_모두_빈_문자열이다() throws IOException {
    // Given
    server.expect(request -> {}).andRespond(json(sample("R26BK01414947-negotiation.json")));

    // When
    List<G2bOpeningRow> rows = client("key").fetchOpeningRows("R26BK01414947");

    // Then
    assertThat(rows).hasSize(3);
    assertThat(rows).extracting(G2bOpeningRow::bidRate).containsOnly("");
  }

  // 4
  @Test
  void 줄_타입의_칸은_정해진_8개뿐이다() {
    // Given & When
    List<String> names =
        java.util.Arrays.stream(G2bOpeningRow.class.getRecordComponents())
            .map(java.lang.reflect.RecordComponent::getName)
            .toList();

    // Then
    assertThat(names)
        .containsExactly(
            "rank",
            "companyName",
            "businessNo",
            "bidAmount",
            "bidRate",
            "remark",
            "bidOrd",
            "rebidNo");
  }

  // 5
  @Test
  void 결과가_없는_공고의_개찰결과는_예외_없이_빈_목록이다() throws IOException {
    // Given
    server.expect(request -> {}).andRespond(json(sample("no-result.json")));

    // When
    List<G2bOpeningRow> rows = client("key").fetchOpeningRows("R26BK99999999");

    // Then
    assertThat(rows).isEmpty();
  }

  // 6
  @Test
  void totalCount가_150이면_두_쪽을_불러_150줄을_순서대로_합친다() {
    // Given
    List<String> first = new ArrayList<>();
    List<String> second = new ArrayList<>();
    for (int i = 0; i < 150; i++) {
      (i < 100 ? first : second).add(rankItem(i));
    }
    List<String> queries = new ArrayList<>();
    server
        .expect(request -> queries.add(request.getURI().getRawQuery()))
        .andRespond(json(page(150, 1, first)));
    server
        .expect(request -> queries.add(request.getURI().getRawQuery()))
        .andRespond(json(page(150, 2, second)));

    // When
    List<G2bOpeningRow> rows = client("key").fetchOpeningRows(GENERAL);

    // Then
    assertThat(rows).hasSize(150);
    assertThat(rows.get(0).companyName()).isEqualTo("업체0");
    assertThat(rows.get(100).companyName()).isEqualTo("업체100");
    assertThat(rows.get(149).companyName()).isEqualTo("업체149");
    assertThat(queries).hasSize(2);
    assertThat(queries.get(0)).contains("pageNo=1");
    assertThat(queries.get(1)).contains("pageNo=2");
    server.verify();
  }

  // 7
  @Test
  void items가_객체_하나로_오면_한_줄이다() {
    // Given
    String body =
        "{\"response\":{\"header\":{\"resultCode\":\"00\",\"resultMsg\":\"정상\"},"
            + "\"body\":{\"items\":"
            + rankItem(0)
            + ",\"numOfRows\":100,\"pageNo\":1,\"totalCount\":1}}}";
    server.expect(request -> {}).andRespond(json(body));

    // When
    List<G2bOpeningRow> rows = client("key").fetchOpeningRows(GENERAL);

    // Then
    assertThat(rows).hasSize(1);
    assertThat(rows.get(0).companyName()).isEqualTo("업체0");
  }

  // 8
  @Test
  void 필드가_없거나_JSON_null이면_그_칸은_null이다() {
    // Given
    List<String> items =
        List.of(
            openingItem(",\"prcbdrNm\":\"없음업체\""),
            openingItem(",\"opengRank\":null,\"prcbdrNm\":\"널업체\""));
    server.expect(request -> {}).andRespond(json(page(2, 1, items)));

    // When
    List<G2bOpeningRow> rows = client("key").fetchOpeningRows(GENERAL);

    // Then
    assertThat(rows).hasSize(2);
    assertThat(rows.get(0).rank()).isNull();
    assertThat(rows.get(0).companyName()).isEqualTo("없음업체");
    assertThat(rows.get(1).rank()).isNull();
  }

  // 9
  @Test
  void 개찰결과_HTTP_500이면_호출_예외가_나고_메시지와_원인에_서비스키가_없다() {
    // Given
    server.expect(request -> {}).andRespond(withServerError());

    // When & Then
    assertThatThrownBy(() -> client("SECRET-KEY-1+2/3=").fetchOpeningRows(GENERAL))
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

  // 10
  @Test
  void 개찰결과_resultCode가_22이면_API_예외가_난다() {
    // Given
    server
        .expect(request -> {})
        .andRespond(
            json(
                "{\"response\":{\"header\":{\"resultCode\":\"22\","
                    + "\"resultMsg\":\"LIMITED_NUMBER_OF_SERVICE_REQUESTS_EXCEEDS_ERROR\"}}}"));

    // When & Then
    assertThatThrownBy(() -> client("key").fetchOpeningRows(GENERAL))
        .isInstanceOf(G2bApiException.class);
  }

  // 11
  @ParameterizedTest
  @NullAndEmptySource
  void 개찰결과_서비스키가_비어_있으면_설정_예외가_나고_호출은_없다(String key) {
    // Given & When & Then
    assertThatThrownBy(() -> client(key).fetchOpeningRows(GENERAL))
        .isInstanceOf(G2bConfigException.class);
    server.verify();
  }
}
