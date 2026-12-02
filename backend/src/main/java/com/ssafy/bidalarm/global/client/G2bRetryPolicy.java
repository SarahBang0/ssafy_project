package com.ssafy.bidalarm.global.client;

import java.time.Duration;
import java.util.List;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** 조달청 호출 재시도 정책. 호출 실패(G2bCallException)만 최대 3번 다시 부른다. */
@Component
public class G2bRetryPolicy {

  private static final Logger log = LoggerFactory.getLogger(G2bRetryPolicy.class);
  private static final List<Duration> WAITS =
      List.of(Duration.ofSeconds(5), Duration.ofSeconds(15), Duration.ofSeconds(45));

  private final G2bRetrySleeper sleeper;

  public G2bRetryPolicy(G2bRetrySleeper sleeper) {
    this.sleeper = sleeper;
  }

  public <T> T call(Supplier<T> call, RetryCounter counter) {
    for (int retry = 0; ; retry++) {
      try {
        return call.get();
      } catch (G2bCallException e) {
        if (retry == WAITS.size()) {
          throw e;
        }
        Duration wait = WAITS.get(retry);
        log.warn(
            "조달청 호출 실패, {}초 뒤 다시 ({}/{}): {}",
            wait.toSeconds(),
            retry + 1,
            WAITS.size(),
            e.getMessage());
        try {
          sleeper.sleep(wait);
        } catch (InterruptedException ie) {
          Thread.currentThread().interrupt();
          throw e;
        }
        counter.increment();
      }
    }
  }
}
