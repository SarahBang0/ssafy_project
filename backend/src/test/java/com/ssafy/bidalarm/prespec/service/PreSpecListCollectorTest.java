package com.ssafy.bidalarm.prespec.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.global.client.G2bApiException;
import com.ssafy.bidalarm.global.client.G2bCallException;
import com.ssafy.bidalarm.global.client.G2bPreSpec;
import com.ssafy.bidalarm.global.client.G2bPreSpecClient;
import com.ssafy.bidalarm.global.client.G2bPreSpecPage;
import com.ssafy.bidalarm.global.client.G2bRetryPolicy;
import com.ssafy.bidalarm.global.client.RetryCounter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PreSpecListCollectorTest {

  private static final String BGN = "202611250000";
  private static final String END = "202611252359";
  private static final int ROWS = 999;

  private G2bPreSpecClient client;
  private PreSpecListCollector collector;

  @BeforeEach
  void setUp() {
    client = mock(G2bPreSpecClient.class);
    collector = new PreSpecListCollector(client, new G2bRetryPolicy(d -> {}));
  }

  private static List<G2bPreSpec> preSpecs(String prefix, int count) {
    List<G2bPreSpec> list = new ArrayList<>();
    for (int i = 0; i < count; i++) {
      list.add(new G2bPreSpec(Map.of("bfSpecRgstNo", prefix + "-" + i), "{}"));
    }
    return list;
  }

  private void givenPage(int pageNo, int totalCount, List<G2bPreSpec> items) {
    when(client.fetchPage(BGN, END, pageNo, ROWS))
        .thenReturn(new G2bPreSpecPage("00", totalCount, pageNo, ROWS, items));
  }

  /** totalCount만큼 사전규격을 999건씩 나눠 1쪽부터 응답하게 한다. */
  private void givenTotal(int totalCount) {
    int pages = Math.max(1, (totalCount + ROWS - 1) / ROWS);
    for (int p = 1; p <= pages; p++) {
      int size = Math.min(ROWS, totalCount - (p - 1) * ROWS);
      givenPage(p, totalCount, preSpecs("p" + p, Math.max(size, 0)));
    }
  }

  // 케이스 1
  @Test
  void 총건수가_241이면_1번만_호출하고_사전규격_241건을_돌려준다() {
    givenTotal(241);

    CollectedPreSpecs result = collector.collect(BGN, END);

    verify(client, times(1)).fetchPage(BGN, END, 1, 999);
    assertThat(result.items()).hasSize(241);
    assertThat(result.callCount()).isEqualTo(1);
  }

  // 케이스 2
  @Test
  void 총건수가_0이어도_1번_호출하고_빈_목록을_돌려준다() {
    givenPage(1, 0, List.of());

    CollectedPreSpecs result = collector.collect(BGN, END);

    verify(client, times(1)).fetchPage(BGN, END, 1, 999);
    assertThat(result.items()).isEmpty();
    assertThat(result.callCount()).isEqualTo(1);
  }

  // 케이스 3
  @Test
  void 총건수가_999이면_1번_호출한다() {
    givenTotal(999);

    CollectedPreSpecs result = collector.collect(BGN, END);

    verify(client, times(1)).fetchPage(eq(BGN), eq(END), anyInt(), eq(999));
    assertThat(result.callCount()).isEqualTo(1);
  }

  // 케이스 4
  @Test
  void 총건수가_1000이면_1쪽과_2쪽_2번_호출한다() {
    givenTotal(1000);

    CollectedPreSpecs result = collector.collect(BGN, END);

    verify(client).fetchPage(BGN, END, 1, 999);
    verify(client).fetchPage(BGN, END, 2, 999);
    verify(client, times(2)).fetchPage(eq(BGN), eq(END), anyInt(), eq(999));
    assertThat(result.callCount()).isEqualTo(2);
  }

  // 케이스 5
  @Test
  void 총건수가_2000이면_3번_호출하고_사전규격_2000건을_쪽_순서대로_합친다() {
    givenPage(1, 2000, preSpecs("p1", 999));
    givenPage(2, 2000, preSpecs("p2", 999));
    givenPage(3, 2000, preSpecs("p3", 2));

    CollectedPreSpecs result = collector.collect(BGN, END);

    verify(client, times(3)).fetchPage(eq(BGN), eq(END), anyInt(), eq(999));
    assertThat(result.items()).hasSize(2000);
    assertThat(result.items().get(0).bfSpecRgstNo()).isEqualTo("p1-0");
    assertThat(result.items().get(998).bfSpecRgstNo()).isEqualTo("p1-998");
    assertThat(result.items().get(999).bfSpecRgstNo()).isEqualTo("p2-0");
    assertThat(result.items().get(1997).bfSpecRgstNo()).isEqualTo("p2-998");
    assertThat(result.items().get(1998).bfSpecRgstNo()).isEqualTo("p3-0");
    assertThat(result.items().get(1999).bfSpecRgstNo()).isEqualTo("p3-1");
    assertThat(result.callCount()).isEqualTo(3);
  }

  // 케이스 6
  @Test
  void 쪽수는_1쪽_totalCount로만_정하고_뒤_쪽의_totalCount는_무시한다() {
    givenPage(1, 1000, preSpecs("p1", 999));
    givenPage(2, 5000, preSpecs("p2", 1));

    CollectedPreSpecs result = collector.collect(BGN, END);

    verify(client, times(2)).fetchPage(eq(BGN), eq(END), anyInt(), eq(999));
    verify(client, never()).fetchPage(anyString(), anyString(), eq(3), anyInt());
    assertThat(result.callCount()).isEqualTo(2);
  }

  // 케이스 7
  @Test
  void 중간_쪽이_비어_있어도_끝_쪽까지_호출하고_받은_것만_합친다() {
    givenPage(1, 2000, preSpecs("p1", 999));
    givenPage(2, 2000, List.of());
    givenPage(3, 2000, preSpecs("p3", 2));

    CollectedPreSpecs result = collector.collect(BGN, END);

    verify(client, times(3)).fetchPage(eq(BGN), eq(END), anyInt(), eq(999));
    assertThat(result.items()).hasSize(999 + 2);
    assertThat(result.callCount()).isEqualTo(3);
  }

  // 케이스 8 (1) 호출 예외
  @Test
  void 중간_쪽에서_호출_예외가_나면_같은_예외를_던지고_다음_쪽은_부르지_않는다() {
    G2bCallException failure = new G2bCallException("타임아웃", null);
    givenPage(1, 2000, preSpecs("p1", 999));
    when(client.fetchPage(BGN, END, 2, ROWS)).thenThrow(failure);

    assertThatThrownBy(() -> collector.collect(BGN, END)).isSameAs(failure);

    verify(client, never()).fetchPage(BGN, END, 3, ROWS);
  }

  // 케이스 8 (2) 코드 22
  @Test
  void 중간_쪽에서_한도초과_22가_나면_같은_예외를_던지고_한도초과_표시를_유지한다() {
    G2bApiException quota = new G2bApiException("22", "LIMITED NUMBER OF SERVICE REQUESTS EXCEEDS");
    givenPage(1, 2000, preSpecs("p1", 999));
    when(client.fetchPage(BGN, END, 2, ROWS)).thenThrow(quota);

    assertThatThrownBy(() -> collector.collect(BGN, END))
        .isSameAs(quota)
        .isInstanceOfSatisfying(
            G2bApiException.class, e -> assertThat(e.isQuotaExceeded()).isTrue());
    verify(client, never()).fetchPage(BGN, END, 3, ROWS);
  }

  // 케이스 9
  @Test
  void 구간이_31일이어도_창을_나누지_않고_시작_끝_한_쌍으로만_부른다() {
    String bgn = "202610300000";
    String end = "202611300000";
    when(client.fetchPage(bgn, end, 1, ROWS))
        .thenReturn(new G2bPreSpecPage("00", 1000, 1, ROWS, preSpecs("p1", 999)));
    when(client.fetchPage(bgn, end, 2, ROWS))
        .thenReturn(new G2bPreSpecPage("00", 1000, 2, ROWS, preSpecs("p2", 1)));

    CollectedPreSpecs result = collector.collect(bgn, end);

    verify(client).fetchPage(bgn, end, 1, 999);
    verify(client).fetchPage(bgn, end, 2, 999);
    verify(client, times(2)).fetchPage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(result.callCount()).isEqualTo(2);
  }

  // 케이스 10
  @Test
  void 한_쪽_안에_같은_사전규격번호가_두_번_있어도_둘_다_남긴다() {
    List<G2bPreSpec> dup =
        List.of(
            new G2bPreSpec(Map.of("bfSpecRgstNo", "R-1"), "{}"),
            new G2bPreSpec(Map.of("bfSpecRgstNo", "R-1"), "{}"));
    givenPage(1, 2, dup);

    CollectedPreSpecs result = collector.collect(BGN, END);

    assertThat(result.items()).hasSize(2);
    assertThat(result.items()).extracting(G2bPreSpec::bfSpecRgstNo).containsExactly("R-1", "R-1");
  }

  // 05.6-5
  @Test
  void 쪽마다_호출_예외_뒤_성공하면_받은_쪽은_다시_안_부르고_재시도_수를_카운터에_쌓는다() {
    G2bCallException e1 = new G2bCallException("실패1", null);
    G2bCallException e2 = new G2bCallException("실패2", null);
    G2bCallException e3 = new G2bCallException("실패3", null);
    when(client.fetchPage(BGN, END, 1, ROWS))
        .thenThrow(e1)
        .thenReturn(new G2bPreSpecPage("00", 1000, 1, ROWS, preSpecs("p1", 999)));
    when(client.fetchPage(BGN, END, 2, ROWS))
        .thenThrow(e2, e3)
        .thenReturn(new G2bPreSpecPage("00", 1000, 2, ROWS, preSpecs("p2", 1)));
    RetryCounter counter = new RetryCounter();

    CollectedPreSpecs result = collector.collect(BGN, END, counter);

    assertThat(result.items()).hasSize(1000);
    assertThat(result.callCount()).isEqualTo(2);
    assertThat(counter.count()).isEqualTo(3);
    verify(client, times(2)).fetchPage(BGN, END, 1, ROWS);
    verify(client, times(3)).fetchPage(BGN, END, 2, ROWS);
  }

  // 05.6-6
  @Test
  void 둘째_쪽이_계속_호출_예외면_마지막_예외를_던지고_셋째_쪽은_부르지_않고_카운터는_3이다() {
    G2bCallException e1 = new G2bCallException("실패1", null);
    G2bCallException e2 = new G2bCallException("실패2", null);
    G2bCallException e3 = new G2bCallException("실패3", null);
    G2bCallException e4 = new G2bCallException("실패4", null);
    givenPage(1, 2000, preSpecs("p1", 999));
    when(client.fetchPage(BGN, END, 2, ROWS)).thenThrow(e1, e2, e3, e4);
    RetryCounter counter = new RetryCounter();

    assertThatThrownBy(() -> collector.collect(BGN, END, counter)).isSameAs(e4);

    verify(client, times(4)).fetchPage(BGN, END, 2, ROWS);
    verify(client, never()).fetchPage(BGN, END, 3, ROWS);
    assertThat(counter.count()).isEqualTo(3);
  }

  // 05.6-7
  @Test
  void 첫_쪽을_재시도한_뒤_둘째_쪽이_한도초과_22면_바로_같은_예외를_던지고_카운터는_1이다() {
    G2bApiException quota = new G2bApiException("22", "LIMITED NUMBER OF SERVICE REQUESTS EXCEEDS");
    when(client.fetchPage(BGN, END, 1, ROWS))
        .thenThrow(new G2bCallException("실패1", null))
        .thenReturn(new G2bPreSpecPage("00", 2000, 1, ROWS, preSpecs("p1", 999)));
    when(client.fetchPage(BGN, END, 2, ROWS)).thenThrow(quota);
    RetryCounter counter = new RetryCounter();

    assertThatThrownBy(() -> collector.collect(BGN, END, counter)).isSameAs(quota);

    verify(client, times(2)).fetchPage(BGN, END, 1, ROWS);
    verify(client, times(1)).fetchPage(BGN, END, 2, ROWS);
    verify(client, never()).fetchPage(BGN, END, 3, ROWS);
    assertThat(counter.count()).isEqualTo(1);
  }
}
