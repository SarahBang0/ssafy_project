package com.ssafy.bidalarm.bid.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.service.BidSummaryOnOpenQueue.SubmitResult;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mockito;
import org.slf4j.LoggerFactory;

/** FR-AI-02.8 상세를 열 때 요약 만들기 대기열 (동시 2·대기 20). 케이스 1~9. */
@Timeout(20)
class BidSummaryOnOpenQueueTest {

  private static final int CONCURRENCY = 2;
  private static final int QUEUE_SIZE = 20;

  private BidSummaryService service;
  private BidSummaryOnOpenQueue queue;

  /** make를 막아 두는 문. 허가를 주면 그만큼 끝난다. */
  private Semaphore gate;

  private ListAppender<ILoggingEvent> appender;
  private Logger rootLogger;

  @BeforeEach
  void setUp() {
    service = mock(BidSummaryService.class);
    gate = new Semaphore(0);
    queue = new BidSummaryOnOpenQueue(service, CONCURRENCY, QUEUE_SIZE);
    rootLogger = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
    appender = new ListAppender<>();
    appender.start();
    rootLogger.addAppender(appender);
  }

  @AfterEach
  void tearDown() {
    gate.release(1000);
    rootLogger.detachAppender(appender);
  }

  private BidNotice notice(int n) {
    BidNotice notice = mock(BidNotice.class);
    when(notice.getBidNo()).thenReturn("R26BK%08d".formatted(n));
    when(notice.getBidOrd()).thenReturn("000");
    return notice;
  }

  /** make가 문이 열릴 때까지 기다리게 한다. */
  private void blockMake() {
    when(service.make(any()))
        .thenAnswer(
            inv -> {
              gate.acquire();
              return BidSummaryResult.SAVED;
            });
  }

  private int makeCalls() {
    return (int)
        Mockito.mockingDetails(service).getInvocations().stream()
            .filter(i -> i.getMethod().getName().equals("make"))
            .count();
  }

  /** 같은 공고를 make가 두 번 불릴 때까지(최대 3초) 다시 넣는다. 아직 만드는 중이면 중복으로 무시된다. */
  private void resubmitUntilTwoCalls(BidNotice notice) throws InterruptedException {
    long end = System.currentTimeMillis() + 3000;
    while (makeCalls() < 2 && System.currentTimeMillis() < end) {
      queue.submit(notice);
      Thread.sleep(20);
    }
  }

  /** 동시 2건을 만들고 있고 기다리는 20건이 찬 상태 (공고 1~22). */
  private void fillQueue() {
    blockMake();
    for (int i = 1; i <= CONCURRENCY + QUEUE_SIZE; i++) {
      assertThat(queue.submit(notice(i))).isEqualTo(SubmitResult.ACCEPTED);
    }
    verify(service, timeout(2000).times(CONCURRENCY)).make(any());
  }

  // 1
  @Test
  void 공고_하나를_넣으면_받고_생성_서비스가_그_공고로_한_번_불린다() {
    // Given
    blockMake();
    BidNotice notice = notice(1);

    // When
    SubmitResult result = queue.submit(notice);

    // Then
    assertThat(result).isEqualTo(SubmitResult.ACCEPTED);
    verify(service, timeout(2000).times(1)).make(notice);
  }

  // 2
  @Test
  void 만드는_중인_같은_공고를_다시_넣어도_받고_make는_한_번이다() throws Exception {
    // Given
    blockMake();
    BidNotice notice = notice(1);
    SubmitResult first = queue.submit(notice);
    verify(service, timeout(2000).times(1)).make(notice);

    // When
    SubmitResult second = queue.submit(notice);
    gate.release(10);
    Thread.sleep(300);

    // Then
    assertThat(first).isEqualTo(SubmitResult.ACCEPTED);
    assertThat(second).isEqualTo(SubmitResult.ACCEPTED);
    verify(service, times(1)).make(any());
  }

  // 3
  @Test
  void 같은_공고를_두_스레드가_동시에_넣어도_make는_한_번이다() throws Exception {
    // Given
    blockMake();
    BidNotice notice = notice(1);
    CountDownLatch start = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      Future<SubmitResult> a =
          pool.submit(
              () -> {
                start.await();
                return queue.submit(notice);
              });
      Future<SubmitResult> b =
          pool.submit(
              () -> {
                start.await();
                return queue.submit(notice);
              });

      // When
      start.countDown();
      a.get(5, TimeUnit.SECONDS);
      b.get(5, TimeUnit.SECONDS);
      verify(service, timeout(2000).times(1)).make(any());
      gate.release(10);
      Thread.sleep(300);

      // Then
      verify(service, times(1)).make(any());
    } finally {
      pool.shutdownNow();
    }
  }

  // 4
  @Test
  void 막아_둔_채_다른_공고_세_건을_넣으면_둘만_만들고_하나_풀면_셋째가_불린다() throws Exception {
    // Given
    blockMake();
    BidNotice third = notice(3);
    queue.submit(notice(1));
    queue.submit(notice(2));
    queue.submit(third);

    // When
    verify(service, timeout(2000).times(2)).make(any());
    Thread.sleep(300);

    // Then
    verify(service, never()).make(third);
    gate.release(1);
    verify(service, timeout(2000).times(1)).make(third);
  }

  // 5
  @Test
  void 만드는_둘과_기다리는_스물이_찬_뒤_새_공고는_가득_참이고_make는_안_불린다() throws Exception {
    // Given
    fillQueue();
    BidNotice extra = notice(99);

    // When
    SubmitResult result = queue.submit(extra);
    gate.release(100);
    Thread.sleep(500);

    // Then
    assertThat(result).isEqualTo(SubmitResult.FULL);
    verify(service, never()).make(extra);
  }

  // 6
  @Test
  void 가득_찬_상태에서_이미_기다리는_공고를_다시_넣으면_받고_make가_늘지_않는다() throws Exception {
    // Given
    fillQueue();

    // When
    SubmitResult result = queue.submit(notice(10));
    Thread.sleep(300);

    // Then
    assertThat(result).isEqualTo(SubmitResult.ACCEPTED);
    assertThat(makeCalls()).isEqualTo(CONCURRENCY);
  }

  // 5 (리뷰 #1482: 거절된 공고는 자리가 나면 다시 넣을 수 있다)
  @Test
  void 가득_참으로_거절된_공고는_자리가_나면_다시_넣어_만들어진다() throws Exception {
    // Given
    fillQueue();
    BidNotice extra = notice(99);
    assertThat(queue.submit(extra)).isEqualTo(SubmitResult.FULL);
    gate.release(100);
    verify(service, timeout(3000).times(CONCURRENCY + QUEUE_SIZE)).make(any());

    // When
    SubmitResult result = queue.submit(extra);

    // Then
    assertThat(result).isEqualTo(SubmitResult.ACCEPTED);
    verify(service, timeout(2000).times(1)).make(extra);
  }

  // 7
  @Test
  void 다_만든_뒤_같은_공고를_다시_넣으면_받고_make가_다시_불린다() throws Exception {
    // Given
    when(service.make(any())).thenReturn(BidSummaryResult.SAVED);
    BidNotice notice = notice(1);
    queue.submit(notice);
    verify(service, timeout(2000).times(1)).make(notice);

    // When
    resubmitUntilTwoCalls(notice);

    // Then
    assertThat(makeCalls()).isEqualTo(2);
  }

  // 8-1
  @Test
  void make가_예외를_던져도_그_공고가_빠져_다시_넣으면_다시_불린다() throws Exception {
    // Given
    when(service.make(any()))
        .thenThrow(new IllegalStateException("실패"))
        .thenReturn(BidSummaryResult.SAVED);
    BidNotice notice = notice(1);
    queue.submit(notice);
    verify(service, timeout(2000).times(1)).make(notice);

    // When
    resubmitUntilTwoCalls(notice);

    // Then
    assertThat(makeCalls()).isEqualTo(2);
  }

  // 8-2
  @Test
  void make가_예외를_던지면_경고_로그가_한_줄_남는다() throws Exception {
    // Given
    when(service.make(any())).thenThrow(new IllegalStateException("실패"));

    // When
    queue.submit(notice(1));
    verify(service, timeout(2000).times(1)).make(any());
    Thread.sleep(500);

    // Then
    long warns =
        appender.list.stream().filter(e -> e.getLevel().isGreaterOrEqual(Level.WARN)).count();
    assertThat(warns).isEqualTo(1);
  }

  // 9
  @ParameterizedTest
  @EnumSource(
      value = BidSummaryResult.class,
      names = {"NOT_TARGET", "NOT_YET", "FAILED"})
  void make가_못_만듦이나_실패로_끝나도_그_공고가_빠져_다시_넣으면_다시_불린다(BidSummaryResult result) throws Exception {
    // Given
    when(service.make(any())).thenReturn(result).thenReturn(BidSummaryResult.SAVED);
    BidNotice notice = notice(1);
    queue.submit(notice);
    verify(service, timeout(2000).times(1)).make(notice);

    // When
    resubmitUntilTwoCalls(notice);

    // Then
    assertThat(makeCalls()).isEqualTo(2);
  }
}
