package com.ssafy.bidalarm.prespec.scheduler;

import com.ssafy.bidalarm.prespec.service.PreSpecCollectRound;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;

/** 앱 시작 직후 사전규격 한 회차를 바로 실행한다 (FR-DATA-05.8). 빈 껍데기. */
public class PreSpecStartupRunner implements ApplicationRunner {

  public PreSpecStartupRunner(PreSpecCollectRound round) {}

  @Override
  public void run(ApplicationArguments args) {}
}
