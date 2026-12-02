package com.ssafy.bidalarm.global.client;

import java.time.Duration;

/** 재시도 사이 대기 장치. 테스트에서는 가짜로 바꾼다. */
public interface G2bRetrySleeper {

  void sleep(Duration duration) throws InterruptedException;
}
