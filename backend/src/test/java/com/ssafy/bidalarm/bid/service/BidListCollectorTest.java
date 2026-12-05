package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.bidalarm.global.client.G2bApiException;
import com.ssafy.bidalarm.global.client.G2bBidClient;
import com.ssafy.bidalarm.global.client.G2bBidNotice;
import com.ssafy.bidalarm.global.client.G2bBidPage;
import com.ssafy.bidalarm.global.client.G2bCallException;
import com.ssafy.bidalarm.global.client.G2bRetryPolicy;
import com.ssafy.bidalarm.global.client.RetryCounter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class BidListCollectorTest {

  private static final String BGN = "202611250000";
  private static final String END = "202611252359";
  private static final int ROWS = 999;

  private G2bBidClient client;
  private BidListCollector collector;

  @BeforeEach
  void setUp() {
    client = mock(G2bBidClient.class);
    collector = new BidListCollector(client, new G2bRetryPolicy(d -> {}));
  }

  private static List<G2bBidNotice> notices(String prefix, int count) {
    List<G2bBidNotice> list = new ArrayList<>();
    for (int i = 0; i < count; i++) {
      String no = prefix + "-" + i;
      list.add(new G2bBidNotice(Map.of("bidNtceNo", no, "bidNtceOrd", "000"), "{}"));
    }
    return list;
  }

  private void givenPage(int pageNo, int totalCount, List<G2bBidNotice> items) {
    when(client.fetchPage(BGN, END, pageNo, ROWS))
        .thenReturn(new G2bBidPage("00", totalCount, pageNo, ROWS, items));
  }

  /** totalCount만큼 공고를 999건씩 나눠 1쪽부터 응답하게 한다. */
  private void givenTotal(int totalCount) {
    int pages = Math.max(1, (totalCount + ROWS - 1) / ROWS);
    for (int p = 1; p <= pages; p++) {
      int size = Math.min(ROWS, totalCount - (p - 1) * ROWS);
      givenPage(p, totalCount, notices("p" + p, Math.max(size, 0)));
    }
  }

  @Test
  void 총건수가_557이면_1번만_호출하고_공고_557건을_돌려준다() {
    givenTotal(557);

    CollectedBids result = collector.collect(BGN, END);

    verify(client, times(1)).fetchPage(BGN, END, 1, 999);
    assertThat(result.items()).hasSize(557);
    assertThat(result.callCount()).isEqualTo(1);
  }

  @Test
  void 총건수가_0이어도_1번_호출하고_빈_목록을_돌려준다() {
    givenPage(1, 0, List.of());

    CollectedBids result = collector.collect(BGN, END);

    verify(client, times(1)).fetchPage(BGN, END, 1, 999);
    assertThat(result.items()).isEmpty();
    assertThat(result.callCount()).isEqualTo(1);
  }

  @Test
  void 총건수가_999이면_1번_호출한다() {
    givenTotal(999);

    CollectedBids result = collector.collect(BGN, END);

    verify(client, times(1)).fetchPage(eq(BGN), eq(END), anyInt(), eq(999));
    assertThat(result.callCount()).isEqualTo(1);
  }

  @Test
  void 총건수가_1000이면_1쪽과_2쪽_2번_호출한다() {
    givenTotal(1000);

    CollectedBids result = collector.collect(BGN, END);

    verify(client).fetchPage(BGN, END, 1, 999);
    verify(client).fetchPage(BGN, END, 2, 999);
    verify(client, times(2)).fetchPage(eq(BGN), eq(END), anyInt(), eq(999));
    assertThat(result.callCount()).isEqualTo(2);
  }

  @Test
  void 총건수가_1998이면_2번_호출한다() {
    givenTotal(1998);

    CollectedBids result = collector.collect(BGN, END);

    verify(client).fetchPage(BGN, END, 1, 999);
    verify(client).fetchPage(BGN, END, 2, 999);
    verify(client, times(2)).fetchPage(eq(BGN), eq(END), anyInt(), eq(999));
    assertThat(result.callCount()).isEqualTo(2);
  }

  @Test
  void 총건수가_2000이면_3번_호출하고_공고_2000건을_쪽_순서대로_합친다() {
    givenPage(1, 2000, notices("p1", 999));
    givenPage(2, 2000, notices("p2", 999));
    givenPage(3, 2000, notices("p3", 2));

    CollectedBids result = collector.collect(BGN, END);

    verify(client, times(3)).fetchPage(eq(BGN), eq(END), anyInt(), eq(999));
    assertThat(result.items()).hasSize(2000);
    assertThat(result.items().get(0).bidNtceNo()).isEqualTo("p1-0");
    assertThat(result.items().get(998).bidNtceNo()).isEqualTo("p1-998");
    assertThat(result.items().get(999).bidNtceNo()).isEqualTo("p2-0");
    assertThat(result.items().get(1997).bidNtceNo()).isEqualTo("p2-998");
    assertThat(result.items().get(1998).bidNtceNo()).isEqualTo("p3-0");
    assertThat(result.items().get(1999).bidNtceNo()).isEqualTo("p3-1");
    assertThat(result.callCount()).isEqualTo(3);
  }

  @Test
  void 쪽수는_1쪽_totalCount로만_정하고_뒤_쪽의_totalCount는_무시한다() {
    givenPage(1, 2000, notices("p1", 999));
    givenPage(2, 5000, notices("p2", 999));
    givenPage(3, 5000, notices("p3", 2));

    CollectedBids result = collector.collect(BGN, END);

    verify(client, times(3)).fetchPage(eq(BGN), eq(END), anyInt(), eq(999));
    verify(client, never()).fetchPage(anyString(), anyString(), eq(4), anyInt());
    assertThat(result.callCount()).isEqualTo(3);
  }

  @Test
  void 중간_쪽이_비어_있어도_끝_쪽까지_호출하고_받은_공고만_합친다() {
    givenPage(1, 2000, notices("p1", 999));
    givenPage(2, 2000, List.of());
    givenPage(3, 2000, notices("p3", 2));

    CollectedBids result = collector.collect(BGN, END);

    verify(client, times(3)).fetchPage(eq(BGN), eq(END), anyInt(), eq(999));
    assertThat(result.items()).hasSize(999 + 2);
    assertThat(result.callCount()).isEqualTo(3);
  }

  @Test
  void 중간_쪽에서_호출_예외가_나면_같은_예외를_던지고_다음_쪽은_부르지_않는다() {
    G2bCallException failure = new G2bCallException("타임아웃", null);
    givenPage(1, 2000, notices("p1", 999));
    when(client.fetchPage(BGN, END, 2, ROWS)).thenThrow(failure);

    assertThatThrownBy(() -> collector.collect(BGN, END)).isSameAs(failure);

    verify(client, never()).fetchPage(BGN, END, 3, ROWS);
  }

  @Test
  void 중간_쪽에서_한도초과_22가_나면_같은_예외를_던지고_한도초과_표시를_유지한다() {
    G2bApiException quota = new G2bApiException("22", "LIMITED NUMBER OF SERVICE REQUESTS EXCEEDS");
    givenPage(1, 2000, notices("p1", 999));
    when(client.fetchPage(BGN, END, 2, ROWS)).thenThrow(quota);

    assertThatThrownBy(() -> collector.collect(BGN, END))
        .isSameAs(quota)
        .isInstanceOfSatisfying(
            G2bApiException.class, e -> assertThat(e.isQuotaExceeded()).isTrue());
  }

  // BUG-172
  private void givenEmptyPageForAnyWindow() {
    when(client.fetchPage(anyString(), anyString(), eq(1), eq(ROWS)))
        .thenReturn(new G2bBidPage("00", 0, 1, ROWS, List.of()));
  }

  // BUG-172
  @Test
  void 구간이_31일이면_6일씩_6창으로_나눠_앞창_끝이_뒤창_시작이다() {
    // Given
    givenEmptyPageForAnyWindow();

    // When
    CollectedBids result = collector.collect("202608301400", "202609301400");

    // Then
    InOrder order = inOrder(client);
    order.verify(client).fetchPage("202608301400", "202609051400", 1, 999);
    order.verify(client).fetchPage("202609051400", "202609111400", 1, 999);
    order.verify(client).fetchPage("202609111400", "202609171400", 1, 999);
    order.verify(client).fetchPage("202609171400", "202609231400", 1, 999);
    order.verify(client).fetchPage("202609231400", "202609291400", 1, 999);
    order.verify(client).fetchPage("202609291400", "202609301400", 1, 999);
    verify(client, never()).fetchPage("202608301400", "202609301400", 1, 999);
    assertThat(result.callCount()).isEqualTo(6);
  }

  // BUG-172
  @Test
  void 구간이_정확히_6일이면_1번만_부른다() {
    // Given
    givenEmptyPageForAnyWindow();

    // When
    CollectedBids result = collector.collect("202611010000", "202611070000");

    // Then
    verify(client, times(1)).fetchPage("202611010000", "202611070000", 1, 999);
    verify(client, times(1)).fetchPage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(result.callCount()).isEqualTo(1);
  }

  // BUG-172
  @Test
  void 구간이_6일_1분이면_2창이다() {
    // Given
    givenEmptyPageForAnyWindow();

    // When
    CollectedBids result = collector.collect("202611010000", "202611070001");

    // Then
    InOrder order = inOrder(client);
    order.verify(client).fetchPage("202611010000", "202611070000", 1, 999);
    order.verify(client).fetchPage("202611070000", "202611070001", 1, 999);
    verify(client, times(2)).fetchPage(anyString(), anyString(), anyInt(), anyInt());
    assertThat(result.callCount()).isEqualTo(2);
  }

  // BUG-172
  @Test
  void 창마다_여러_쪽이면_창_순서와_쪽_순서대로_합친다() {
    // Given
    when(client.fetchPage("202611010000", "202611070000", 1, ROWS))
        .thenReturn(new G2bBidPage("00", 1000, 1, ROWS, notices("w1p1", 999)));
    when(client.fetchPage("202611010000", "202611070000", 2, ROWS))
        .thenReturn(new G2bBidPage("00", 1000, 2, ROWS, notices("w1p2", 1)));
    when(client.fetchPage("202611070000", "202611130000", 1, ROWS))
        .thenReturn(new G2bBidPage("00", 5, 1, ROWS, notices("w2p1", 5)));

    // When
    CollectedBids result = collector.collect("202611010000", "202611130000");

    // Then
    InOrder order = inOrder(client);
    order.verify(client).fetchPage("202611010000", "202611070000", 1, 999);
    order.verify(client).fetchPage("202611010000", "202611070000", 2, 999);
    order.verify(client).fetchPage("202611070000", "202611130000", 1, 999);
    assertThat(result.items()).hasSize(999 + 1 + 5);
    assertThat(result.items().get(0).bidNtceNo()).isEqualTo("w1p1-0");
    assertThat(result.items().get(998).bidNtceNo()).isEqualTo("w1p1-998");
    assertThat(result.items().get(999).bidNtceNo()).isEqualTo("w1p2-0");
    assertThat(result.items().get(1000).bidNtceNo()).isEqualTo("w2p1-0");
    assertThat(result.items().get(1004).bidNtceNo()).isEqualTo("w2p1-4");
    assertThat(result.callCount()).isEqualTo(3);
  }

  // BUG-172
  @Test
  void 중간_창에서_예외가_나면_같은_예외를_던지고_다음_창은_부르지_않는다() {
    // Given
    G2bCallException failure = new G2bCallException("타임아웃", null);
    when(client.fetchPage("202611010000", "202611070000", 1, ROWS))
        .thenReturn(new G2bBidPage("00", 0, 1, ROWS, List.of()));
    when(client.fetchPage("202611070000", "202611130000", 1, ROWS)).thenThrow(failure);

    // When / Then
    assertThatThrownBy(() -> collector.collect("202611010000", "202611150000")).isSameAs(failure);
    verify(client, never()).fetchPage("202611130000", "202611150000", 1, ROWS);
  }

  // BUG-172
  @Test
  void 중간_창에서_한도초과_22가_나면_같은_예외를_던지고_한도초과_표시를_유지한다() {
    // Given
    G2bApiException quota = new G2bApiException("22", "LIMITED NUMBER OF SERVICE REQUESTS EXCEEDS");
    when(client.fetchPage("202611010000", "202611070000", 1, ROWS))
        .thenReturn(new G2bBidPage("00", 0, 1, ROWS, List.of()));
    when(client.fetchPage("202611070000", "202611130000", 1, ROWS)).thenThrow(quota);

    // When / Then
    assertThatThrownBy(() -> collector.collect("202611010000", "202611150000"))
        .isSameAs(quota)
        .isInstanceOfSatisfying(
            G2bApiException.class, e -> assertThat(e.isQuotaExceeded()).isTrue());
    verify(client, never()).fetchPage("202611130000", "202611150000", 1, ROWS);
  }

  // FR-DATA-05.4
  @Test
  void 둘째_쪽이_호출_예외_뒤_성공하면_두_쪽을_합치고_재시도_수를_센다() {
    // Given
    givenPage(1, 1000, notices("p1", 999));
    when(client.fetchPage(BGN, END, 2, ROWS))
        .thenThrow(new G2bCallException("타임아웃", null))
        .thenReturn(new G2bBidPage("00", 1000, 2, ROWS, notices("p2", 1)));
    RetryCounter counter = new RetryCounter();

    // When
    CollectedBids result = collector.collect(BGN, END, counter);

    // Then
    assertThat(result.items()).hasSize(1000);
    assertThat(result.callCount()).isEqualTo(2);
    assertThat(counter.count()).isEqualTo(1);
    verify(client, times(1)).fetchPage(BGN, END, 1, ROWS);
    verify(client, times(2)).fetchPage(BGN, END, 2, ROWS);
  }

  // FR-DATA-05.4
  @Test
  void 첫째_쪽이_호출_예외_뒤_성공하면_재시도한_쪽의_총건수로_쪽_수를_정한다() {
    // Given
    when(client.fetchPage(BGN, END, 1, ROWS))
        .thenThrow(new G2bCallException("타임아웃", null))
        .thenReturn(new G2bBidPage("00", 1000, 1, ROWS, notices("p1", 999)));
    givenPage(2, 1000, notices("p2", 1));
    RetryCounter counter = new RetryCounter();

    // When
    CollectedBids result = collector.collect(BGN, END, counter);

    // Then
    assertThat(result.items()).hasSize(1000);
    assertThat(result.callCount()).isEqualTo(2);
    assertThat(counter.count()).isEqualTo(1);
  }

  // FR-DATA-05.4
  @Test
  void 둘째_쪽이_계속_호출_예외면_마지막_예외를_던지고_셋째_쪽은_부르지_않는다() {
    // Given
    G2bCallException e1 = new G2bCallException("실패1", null);
    G2bCallException e2 = new G2bCallException("실패2", null);
    G2bCallException e3 = new G2bCallException("실패3", null);
    G2bCallException e4 = new G2bCallException("실패4", null);
    givenPage(1, 2000, notices("p1", 999));
    when(client.fetchPage(BGN, END, 2, ROWS)).thenThrow(e1, e2, e3, e4);
    RetryCounter counter = new RetryCounter();

    // When / Then
    assertThatThrownBy(() -> collector.collect(BGN, END, counter)).isSameAs(e4);
    verify(client, times(4)).fetchPage(BGN, END, 2, ROWS);
    verify(client, never()).fetchPage(BGN, END, 3, ROWS);
    assertThat(counter.count()).isEqualTo(3);
  }

  // FR-DATA-05.4
  @Test
  void 둘째_쪽이_한도초과_22면_재시도하지_않고_같은_예외를_던진다() {
    // Given
    G2bApiException quota = new G2bApiException("22", "LIMITED NUMBER OF SERVICE REQUESTS EXCEEDS");
    givenPage(1, 2000, notices("p1", 999));
    when(client.fetchPage(BGN, END, 2, ROWS)).thenThrow(quota);
    RetryCounter counter = new RetryCounter();

    // When / Then
    assertThatThrownBy(() -> collector.collect(BGN, END, counter)).isSameAs(quota);
    verify(client, times(1)).fetchPage(BGN, END, 2, ROWS);
    verify(client, never()).fetchPage(BGN, END, 3, ROWS);
    assertThat(counter.count()).isEqualTo(0);
  }

  // FR-DATA-05.4
  @Test
  void 여러_창의_재시도_수는_한_카운터에_합쳐진다() {
    // Given
    G2bCallException failure = new G2bCallException("타임아웃", null);
    when(client.fetchPage("202611010000", "202611070000", 1, ROWS))
        .thenThrow(failure)
        .thenReturn(new G2bBidPage("00", 1, 1, ROWS, notices("w1", 1)));
    when(client.fetchPage("202611070000", "202611130000", 1, ROWS))
        .thenReturn(new G2bBidPage("00", 1, 1, ROWS, notices("w2", 1)));
    when(client.fetchPage("202611130000", "202611140000", 1, ROWS))
        .thenThrow(failure, failure)
        .thenReturn(new G2bBidPage("00", 1, 1, ROWS, notices("w3", 1)));
    RetryCounter counter = new RetryCounter();

    // When
    CollectedBids result = collector.collect("202611010000", "202611140000", counter);

    // Then
    assertThat(result.items())
        .extracting(G2bBidNotice::bidNtceNo)
        .containsExactly("w1-0", "w2-0", "w3-0");
    assertThat(result.callCount()).isEqualTo(3);
    assertThat(counter.count()).isEqualTo(3);
  }

  // FR-DATA-05.4
  @Test
  void 둘째_창이_계속_예외면_마지막_예외를_던지고_셋째_창은_부르지_않으며_앞창_재시도도_센다() {
    // Given
    G2bCallException e1 = new G2bCallException("실패1", null);
    G2bCallException e2 = new G2bCallException("실패2", null);
    G2bCallException e3 = new G2bCallException("실패3", null);
    G2bCallException e4 = new G2bCallException("실패4", null);
    when(client.fetchPage("202611010000", "202611070000", 1, ROWS))
        .thenThrow(new G2bCallException("한 번", null))
        .thenReturn(new G2bBidPage("00", 0, 1, ROWS, List.of()));
    when(client.fetchPage("202611070000", "202611130000", 1, ROWS)).thenThrow(e1, e2, e3, e4);
    RetryCounter counter = new RetryCounter();

    // When / Then
    assertThatThrownBy(() -> collector.collect("202611010000", "202611140000", counter))
        .isSameAs(e4);
    verify(client, never()).fetchPage("202611130000", "202611140000", 1, ROWS);
    assertThat(counter.count()).isEqualTo(4);
  }

  // FR-DATA-05.4
  @Test
  void 카운터_없는_collect도_재시도하고_수는_버린다() {
    // Given
    givenPage(1, 1000, notices("p1", 999));
    when(client.fetchPage(BGN, END, 2, ROWS))
        .thenThrow(new G2bCallException("타임아웃", null))
        .thenReturn(new G2bBidPage("00", 1000, 2, ROWS, notices("p2", 1)));

    // When
    CollectedBids result = collector.collect(BGN, END);

    // Then
    assertThat(result.items()).hasSize(1000);
    assertThat(result.callCount()).isEqualTo(2);
  }
}
