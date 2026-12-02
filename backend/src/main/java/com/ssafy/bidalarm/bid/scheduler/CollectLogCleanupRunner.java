package com.ssafy.bidalarm.bid.scheduler;

import com.ssafy.bidalarm.bid.service.CollectLogRecorder;
import java.time.Clock;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;

/** 앱 시작 때 남은 RUNNING 이력을 정리한다 (FR-DATA-05.8). 빈 껍데기. */
public class CollectLogCleanupRunner implements ApplicationRunner {

  public CollectLogCleanupRunner(CollectLogRecorder recorder, Clock clock) {}

  @Override
  public void run(ApplicationArguments args) {}
}
