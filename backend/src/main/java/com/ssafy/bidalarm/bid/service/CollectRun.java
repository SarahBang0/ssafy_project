package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.global.client.G2bApiException;
import com.ssafy.bidalarm.global.collect.CollectTally;
import java.time.Clock;
import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 수집 한 번 실행의 이력 한 행. RUNNING으로 시작해 SUCCESS나 FAILED로 끝낸다. 정기 수집·초기 적재, 공고·사전규격 공통 (#451).
 *
 * <p>name은 로그 문구의 앞부분이다 (예: "BID 수집", "초기 적재").
 */
public class CollectRun {

  private static final Logger log = LoggerFactory.getLogger(CollectRun.class);

  private final CollectLogRecorder recorder;
  private final Clock clock;
  private final String name;
  private final CollectRange range;
  private final long id;
  private final CollectTally tally = new CollectTally();

  private CollectRun(
      CollectLogRecorder recorder, Clock clock, String name, CollectRange range, long id) {
    this.recorder = recorder;
    this.clock = clock;
    this.name = name;
    this.range = range;
    this.id = id;
  }

  /** 전체 구간으로 RUNNING 행을 만든다. 기록이 실패하면 예외를 그대로 던진다 (행 없음, 받기 전). */
  public static CollectRun start(
      CollectLogRecorder recorder,
      Clock clock,
      CollectJobType jobType,
      String name,
      CollectRange range,
      LocalDateTime startedAt) {
    long id = recorder.start(jobType, range.start(), range.end(), startedAt);
    return new CollectRun(recorder, clock, name, range, id);
  }

  /** 이 실행의 건수·재시도 누적기. 받기·저장에 넘긴다. */
  public CollectTally tally() {
    return tally;
  }

  /** 행을 SUCCESS로 바꾼다. 기록이 실패하면 ERROR 로그를 남기고 예외를 던진다 (행은 RUNNING). */
  public void succeed() {
    try {
      recorder.succeed(
          id,
          tally.inserted(),
          tally.updated(),
          tally.failed(),
          tally.retryCount(),
          LocalDateTime.now(clock));
    } catch (RuntimeException e) {
      log.error("{} 이력 SUCCESS 기록 실패: 구간 {}~{}", name, range.startParam(), range.endParam(), e);
      throw e;
    }
  }

  /** 행을 FAILED로 바꾼다. 기록이 실패해도 던지지 않고 cause에 suppressed로 붙인다 (원래 예외를 가리지 않게). */
  public void fail(RuntimeException cause) {
    fail(range, "", cause);
  }

  /** 여러 구간 중 하나가 실패했을 때. 행은 전체 구간이라 메시지 맨 앞에 실패한 구간을 쓴다. */
  public void failAt(CollectRange failed, RuntimeException cause) {
    fail(failed, "구간 " + failed.startParam() + "~" + failed.endParam() + ": ", cause);
  }

  private void fail(CollectRange failed, String messagePrefix, RuntimeException cause) {
    log.error("{} 실패: 구간 {}~{}", name, failed.startParam(), failed.endParam(), cause);
    String detail =
        cause.getMessage() != null ? cause.getMessage() : cause.getClass().getSimpleName();
    try {
      recorder.fail(
          id,
          cause instanceof G2bApiException api ? api.getCode() : null,
          messagePrefix + detail,
          tally.inserted(),
          tally.updated(),
          tally.failed(),
          tally.retryCount(),
          LocalDateTime.now(clock));
    } catch (RuntimeException recordFailure) {
      log.error(
          "{} 이력 FAILED 기록 실패: 구간 {}~{}",
          name,
          failed.startParam(),
          failed.endParam(),
          recordFailure);
      cause.addSuppressed(recordFailure);
    }
  }
}
