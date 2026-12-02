package com.ssafy.bidalarm.global.collect;

import com.ssafy.bidalarm.global.client.RetryCounter;

/** 한 회차의 재시도·신규·변경·실패 건수 누적기. 회차마다 새로 만든다 (FR-DATA-05.5). */
public class CollectTally {

  private final RetryCounter retryCounter = new RetryCounter();
  private int inserted;
  private int updated;
  private int failed;

  public RetryCounter retryCounter() {
    return retryCounter;
  }

  public void add(int inserted, int updated, int failed) {
    this.inserted += inserted;
    this.updated += updated;
    this.failed += failed;
  }

  public int inserted() {
    return inserted;
  }

  public int updated() {
    return updated;
  }

  public int failed() {
    return failed;
  }

  public int retryCount() {
    return retryCounter.count();
  }
}
