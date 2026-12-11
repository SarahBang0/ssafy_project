package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidNotice;
import jakarta.annotation.PreDestroy;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 상세를 열 때 요약 만들기 대기열. FR-AI-02.8 */
@Slf4j
@Component
public class BidSummaryOnOpenQueue {

  public enum SubmitResult {
    ACCEPTED,
    FULL
  }

  private final BidSummaryService service;
  private final int concurrency;
  private final int queueSize;
  private final ThreadPoolExecutor executor;

  /** 만드는 중이거나 기다리는 공고 (공고번호+차수) */
  private final Set<String> inFlight = ConcurrentHashMap.newKeySet();

  @Autowired
  public BidSummaryOnOpenQueue(
      BidSummaryService service,
      @Value("${ai.summary.on-open.concurrency:2}") int concurrency,
      @Value("${ai.summary.on-open.queue-size:20}") int queueSize) {
    this.service = service;
    this.concurrency = concurrency;
    this.queueSize = queueSize;
    AtomicInteger seq = new AtomicInteger();
    this.executor =
        new ThreadPoolExecutor(
            concurrency,
            concurrency,
            0L,
            TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(queueSize),
            r -> {
              Thread t = new Thread(r, "bid-summary-on-open-" + seq.incrementAndGet());
              t.setDaemon(true);
              return t;
            });
  }

  public SubmitResult submit(BidNotice notice) {
    String key = notice.getBidNo() + "-" + notice.getBidOrd();
    if (!inFlight.add(key)) {
      return SubmitResult.ACCEPTED;
    }
    try {
      executor.execute(() -> run(notice, key));
    } catch (RejectedExecutionException e) {
      inFlight.remove(key);
      return SubmitResult.FULL;
    }
    return SubmitResult.ACCEPTED;
  }

  private void run(BidNotice notice, String key) {
    try {
      BidSummaryResult result = service.make(notice);
      if (result == BidSummaryResult.FAILED) {
        log.warn("상세 열 때 요약 만들기 실패: bidNo={}", notice.getBidNo());
      } else {
        log.info("상세 열 때 요약 만들기: bidNo={} result={}", notice.getBidNo(), result);
      }
    } catch (RuntimeException e) {
      log.warn("상세 열 때 요약 만들기 예외: bidNo={} {}", notice.getBidNo(), e.getClass().getSimpleName());
    } finally {
      inFlight.remove(key);
    }
  }

  public int concurrency() {
    return concurrency;
  }

  public int queueSize() {
    return queueSize;
  }

  @PreDestroy
  void shutdown() {
    executor.shutdown();
  }
}
