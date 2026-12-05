package com.ssafy.bidalarm.bid.scheduler;

import com.ssafy.bidalarm.bid.service.LimitCollectRound;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;

/** 앱 시작 직후 제한 한 회차를 바로 실행한다 (FR-DATA-07.5). Red 단계 빈 껍데기. */
public class LimitStartupRunner implements ApplicationRunner {

  public LimitStartupRunner(LimitCollectRound round) {}

  @Override
  public void run(ApplicationArguments args) {
    throw new UnsupportedOperationException("FR-DATA-07.5 미구현");
  }
}
