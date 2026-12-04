package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.ssafy.bidalarm.global.client.G2bApiException;
import com.ssafy.bidalarm.global.client.G2bCallException;
import com.ssafy.bidalarm.global.client.G2bClientProperties;
import com.ssafy.bidalarm.global.client.G2bLimitClient;
import com.ssafy.bidalarm.global.client.G2bLimitPage;
import com.ssafy.bidalarm.global.client.G2bRetryPolicy;
import com.ssafy.bidalarm.global.client.RetryCounter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** FR-DATA-07.2 지역·면허 끝 페이지까지 받기. 가짜 Client(Mockito)와 docs/samples 실제 응답. */
class LimitListCollectorTest {

  private static final Path DIR = Path.of("..", "docs", "samples", "bid");
  private static final String BGN = "202611250000";
  private static final String END = "202611252359";
  private static final int ROWS = 999;

  private G2bLimitClient client;
  private LimitListCollector collector;

  @BeforeEach
  void setUp() {
    client = mock(G2bLimitClient.class);
    collector = new LimitListCollector(client, new G2bRetryPolicy(d -> {}));
  }

  private static List<Map<String, String>> rows(String prefix, int count) {
    List<Map<String, String>> list = new ArrayList<>();
    for (int i = 0; i < count; i++) {
      list.add(Map.of("bidNtceNo", prefix + "-" + i, "bidNtceOrd", "000"));
    }
    return list;
  }

  private static G2bLimitPage page(int total, int pageNo, List<Map<String, String>> items) {
    return new G2bLimitPage("00", total, pageNo, ROWS, items);
  }

  private void givenRegion(String bgn, String end, int pageNo, G2bLimitPage page) {
    when(client.fetchRegionPage(bgn, end, pageNo, ROWS)).thenReturn(page);
  }

  private void givenLicense(String bgn, String end, int pageNo, G2bLimitPage page) {
    when(client.fetchLicensePage(bgn, end, pageNo, ROWS)).thenReturn(page);
  }

  /** totalCount만큼 행을 999건씩 나눠 1쪽부터 응답하게 한다. 행 수와 totalCount가 맞는다. */
  private void givenRegionTotal(String bgn, String end, int total) {
    int pages = Math.max(1, (total + ROWS - 1) / ROWS);
    for (int p = 1; p <= pages; p++) {
      int size = Math.max(0, Math.min(ROWS, total - (p - 1) * ROWS));
      givenRegion(bgn, end, p, page(total, p, rows("r" + p, size)));
    }
  }

  private void givenEmptyForAnyWindow() {
    when(client.fetchRegionPage(anyString(), anyString(), anyInt(), anyInt()))
        .thenReturn(page(0, 1, List.of()));
    when(client.fetchLicensePage(anyString(), anyString(), anyInt(), anyInt()))
        .thenReturn(page(0, 1, List.of()));
  }

  private static String sample(String name) throws IOException {
    return Files.readString(DIR.resolve(name), StandardCharsets.UTF_8);
  }

  // 1
  @Test
  void 실제_샘플_4쪽을_지역_1_2쪽_면허_1_2쪽_순서로_받아_합친다() throws IOException {
    // Given
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    String[][] calls = {
      {"getBidPblancListInfoPrtcptPsblRgn", "1", "PrtcptPsblRgn__20261016-day-p1"},
      {"getBidPblancListInfoPrtcptPsblRgn", "2", "PrtcptPsblRgn__20261016-day-p2"},
      {"getBidPblancListInfoLicenseLimit", "1", "LicenseLimit__20261016-day-p1"},
      {"getBidPblancListInfoLicenseLimit", "2", "LicenseLimit__20261016-day-p2"},
    };
    for (String[] c : calls) {
      server
          .expect(requestTo(Matchers.containsString("/" + c[0] + "?")))
          .andExpect(queryParam("pageNo", c[1]))
          .andRespond(
              withSuccess(
                  sample("getBidPblancListInfo" + c[2] + ".json"), MediaType.APPLICATION_JSON));
    }
    G2bLimitClient real = new G2bLimitClient(builder, G2bClientProperties.defaults(), "test-key");
    LimitListCollector sampleCollector = new LimitListCollector(real, new G2bRetryPolicy(d -> {}));

    // When
    CollectedLimits result =
        sampleCollector.collect("202610160000", "202610162359", new RetryCounter());

    // Then
    server.verify();
    assertThat(result.regions()).hasSize(1721);
    assertThat(result.licenses()).hasSize(1639);
    assertThat(result.licenses())
        .filteredOn(
            r -> "R26BK01776565".equals(r.get("bidNtceNo")) && "000".equals(r.get("bidNtceOrd")))
        .hasSize(2);
    assertThat(result.callCount()).isEqualTo(4);
  }

  // 2
  @Test
  void 지역_전체가_0이면_1번_부르고_빈_목록이다() {
    // Given
    givenRegionTotal(BGN, END, 0);
    givenLicense(BGN, END, 1, page(0, 1, List.of()));

    // When
    CollectedLimits result = collector.collect(BGN, END, new RetryCounter());

    // Then
    verify(client, times(1)).fetchRegionPage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(result.regions()).isEmpty();
  }

  // 2
  @Test
  void 지역_전체가_999이면_1번만_부른다() {
    // Given
    givenRegionTotal(BGN, END, 999);
    givenLicense(BGN, END, 1, page(0, 1, List.of()));

    // When
    CollectedLimits result = collector.collect(BGN, END, new RetryCounter());

    // Then
    verify(client, times(1)).fetchRegionPage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(result.regions()).hasSize(999);
  }

  // 2
  @Test
  void 지역_전체가_1000이면_2번_부른다() {
    // Given
    givenRegionTotal(BGN, END, 1000);
    givenLicense(BGN, END, 1, page(0, 1, List.of()));

    // When
    CollectedLimits result = collector.collect(BGN, END, new RetryCounter());

    // Then
    verify(client).fetchRegionPage(BGN, END, 1, ROWS);
    verify(client).fetchRegionPage(BGN, END, 2, ROWS);
    verify(client, times(2)).fetchRegionPage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(result.regions()).hasSize(1000);
  }

  // 3
  @Test
  void 지역_2쪽의_전체_숫자가_달라도_1쪽_숫자로만_쪽_수를_정한다() {
    // Given
    givenRegion(BGN, END, 1, page(1000, 1, rows("r1", 999)));
    givenRegion(BGN, END, 2, page(5000, 2, rows("r2", 1)));
    givenLicense(BGN, END, 1, page(0, 1, List.of()));

    // When
    CollectedLimits result = collector.collect(BGN, END, new RetryCounter());

    // Then
    verify(client, times(2)).fetchRegionPage(anyString(), anyString(), anyInt(), anyInt());
    verify(client, never()).fetchRegionPage(BGN, END, 3, ROWS);
    assertThat(result.regions()).hasSize(1000);
  }

  // 4
  @Test
  void 구간이_정확히_6일이면_지역_1창_면허_1창이다() {
    // Given
    givenEmptyForAnyWindow();

    // When
    collector.collect("202611010000", "202611070000", new RetryCounter());

    // Then
    verify(client, times(1)).fetchRegionPage("202611010000", "202611070000", 1, ROWS);
    verify(client, times(1)).fetchLicensePage("202611010000", "202611070000", 1, ROWS);
    verify(client, times(1)).fetchRegionPage(anyString(), anyString(), anyInt(), anyInt());
    verify(client, times(1)).fetchLicensePage(anyString(), anyString(), anyInt(), anyInt());
  }

  // 4
  @Test
  void 구간이_6일_1분이면_2창이고_지역의_모든_창_뒤에_면허를_받는다() {
    // Given
    givenEmptyForAnyWindow();

    // When
    collector.collect("202611010000", "202611070001", new RetryCounter());

    // Then
    InOrder order = inOrder(client);
    order.verify(client).fetchRegionPage("202611010000", "202611070000", 1, ROWS);
    order.verify(client).fetchRegionPage("202611070000", "202611070001", 1, ROWS);
    order.verify(client).fetchLicensePage("202611010000", "202611070000", 1, ROWS);
    order.verify(client).fetchLicensePage("202611070000", "202611070001", 1, ROWS);
  }

  // 4
  @Test
  void 구간이_12일이면_2창이고_앞_창의_끝이_뒤_창의_시작이다() {
    // Given
    givenEmptyForAnyWindow();

    // When
    collector.collect("202611010000", "202611130000", new RetryCounter());

    // Then
    InOrder order = inOrder(client);
    order.verify(client).fetchRegionPage("202611010000", "202611070000", 1, ROWS);
    order.verify(client).fetchRegionPage("202611070000", "202611130000", 1, ROWS);
    order.verify(client).fetchLicensePage("202611010000", "202611070000", 1, ROWS);
    order.verify(client).fetchLicensePage("202611070000", "202611130000", 1, ROWS);
    verify(client, never()).fetchRegionPage("202611010000", "202611130000", 1, ROWS);
  }

  // 5
  @Test
  void 같은_행이_두_창에_오면_두_번_들어_있는_그대로_돌려준다() {
    // Given
    Map<String, String> same = Map.of("bidNtceNo", "R26BK00000001", "bidNtceOrd", "000");
    givenRegion("202611010000", "202611070000", 1, page(1, 1, List.of(same)));
    givenRegion("202611070000", "202611130000", 1, page(1, 1, List.of(same)));
    givenLicense("202611010000", "202611070000", 1, page(0, 1, List.of()));
    givenLicense("202611070000", "202611130000", 1, page(0, 1, List.of()));

    // When
    CollectedLimits result = collector.collect("202611010000", "202611130000", new RetryCounter());

    // Then
    assertThat(result.regions()).containsExactly(same, same);
  }

  // 6
  @Test
  void 지역_2쪽이_4번_모두_실패하면_마지막_예외를_던지고_남은_쪽과_면허는_부르지_않는다() {
    // Given
    G2bCallException e1 = new G2bCallException("실패1", null);
    G2bCallException e2 = new G2bCallException("실패2", null);
    G2bCallException e3 = new G2bCallException("실패3", null);
    G2bCallException e4 = new G2bCallException("실패4", null);
    givenRegion(BGN, END, 1, page(2000, 1, rows("r1", 999)));
    when(client.fetchRegionPage(BGN, END, 2, ROWS)).thenThrow(e1, e2, e3, e4);
    RetryCounter counter = new RetryCounter();

    // When / Then
    assertThatThrownBy(() -> collector.collect(BGN, END, counter)).isSameAs(e4);
    verify(client, times(4)).fetchRegionPage(BGN, END, 2, ROWS);
    verify(client, never()).fetchRegionPage(BGN, END, 3, ROWS);
    verify(client, never()).fetchLicensePage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(counter.count()).isEqualTo(3);
  }

  // 7
  @Test
  void 면허_1쪽이_한도초과_22면_재시도_없이_같은_예외를_던지고_한도초과_표시를_유지한다() {
    // Given
    G2bApiException quota = new G2bApiException("22", "LIMITED NUMBER OF SERVICE REQUESTS EXCEEDS");
    givenRegionTotal(BGN, END, 1);
    when(client.fetchLicensePage(BGN, END, 1, ROWS)).thenThrow(quota);
    RetryCounter counter = new RetryCounter();

    // When / Then
    assertThatThrownBy(() -> collector.collect(BGN, END, counter))
        .isSameAs(quota)
        .isInstanceOfSatisfying(
            G2bApiException.class, e -> assertThat(e.isQuotaExceeded()).isTrue());
    verify(client, times(1)).fetchLicensePage(anyString(), anyString(), anyInt(), anyInt());
    verify(client, never()).fetchLicensePage(BGN, END, 2, ROWS);
    assertThat(counter.count()).isEqualTo(0);
  }

  // 8
  @Test
  void 면허_2쪽이_한_번_실패한_뒤_성공하면_모두_합치고_재시도_1이며_호출_횟수에는_안_넣는다() {
    // Given
    givenRegionTotal(BGN, END, 1);
    givenLicense(BGN, END, 1, page(1000, 1, rows("l1", 999)));
    when(client.fetchLicensePage(BGN, END, 2, ROWS))
        .thenThrow(new G2bCallException("타임아웃", null))
        .thenReturn(page(1000, 2, rows("l2", 1)));
    RetryCounter counter = new RetryCounter();

    // When
    CollectedLimits result = collector.collect(BGN, END, counter);

    // Then
    assertThat(result.regions()).hasSize(1);
    assertThat(result.licenses()).hasSize(1000);
    assertThat(result.callCount()).isEqualTo(3);
    assertThat(counter.count()).isEqualTo(1);
    verify(client, times(1)).fetchLicensePage(BGN, END, 1, ROWS);
    verify(client, times(2)).fetchLicensePage(BGN, END, 2, ROWS);
    verify(client, times(1)).fetchRegionPage(BGN, END, 1, ROWS);
  }

  // 9
  @Test
  void 지역_1쪽이_전체_5인데_4행이면_호출_예외이고_남은_창과_면허는_부르지_않는다() {
    // Given
    givenRegion("202611010000", "202611070000", 1, page(5, 1, rows("r1", 4)));
    RetryCounter counter = new RetryCounter();

    // When / Then
    assertThatThrownBy(() -> collector.collect("202611010000", "202611130000", counter))
        .isInstanceOf(G2bCallException.class);
    verify(client, times(1)).fetchRegionPage(anyString(), anyString(), anyInt(), anyInt());
    verify(client, never()).fetchRegionPage("202611070000", "202611130000", 1, ROWS);
    verify(client, never()).fetchLicensePage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(counter.count()).isEqualTo(0);
  }

  // 9
  @Test
  void 지역_전체_1000인데_2쪽이_빈_목록이면_호출_예외이고_남은_창과_면허는_부르지_않는다() {
    // Given
    givenRegion("202611010000", "202611070000", 1, page(1000, 1, rows("r1", 999)));
    givenRegion("202611010000", "202611070000", 2, page(1000, 2, List.of()));
    RetryCounter counter = new RetryCounter();

    // When / Then
    assertThatThrownBy(() -> collector.collect("202611010000", "202611130000", counter))
        .isInstanceOf(G2bCallException.class);
    verify(client, times(2)).fetchRegionPage(anyString(), anyString(), anyInt(), anyInt());
    verify(client, never()).fetchRegionPage("202611070000", "202611130000", 1, ROWS);
    verify(client, never()).fetchLicensePage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(counter.count()).isEqualTo(0);
  }
}
