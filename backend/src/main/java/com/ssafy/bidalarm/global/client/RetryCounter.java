package com.ssafy.bidalarm.global.client;

/** 재시도 횟수 카운터. */
public class RetryCounter {

  private int count = 0;

  public int count() {
    return count;
  }

  public void increment() {
    count++;
  }
}
