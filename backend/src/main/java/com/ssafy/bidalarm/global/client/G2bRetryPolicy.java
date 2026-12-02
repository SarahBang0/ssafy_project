package com.ssafy.bidalarm.global.client;

import java.util.function.Supplier;

/** 조달청 호출 재시도 정책. */
public class G2bRetryPolicy {

  public G2bRetryPolicy(G2bRetrySleeper sleeper) {}

  public <T> T call(Supplier<T> call, RetryCounter counter) {
    throw new UnsupportedOperationException("미구현");
  }
}
