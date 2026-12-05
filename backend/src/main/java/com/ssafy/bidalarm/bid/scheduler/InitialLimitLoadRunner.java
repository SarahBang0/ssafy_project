package com.ssafy.bidalarm.bid.scheduler;

import com.ssafy.bidalarm.bid.service.InitialLimitLoader;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;

/** 설정을 켜면 앱 시작 때 제한 초기 적재를 한 번 부른다 (FR-DATA-07.6). 껍데기: Green에서 구현. */
public class InitialLimitLoadRunner implements ApplicationRunner {

  private final InitialLimitLoader loader;

  public InitialLimitLoadRunner(InitialLimitLoader loader) {
    this.loader = loader;
  }

  @Override
  public void run(ApplicationArguments args) {
    throw new UnsupportedOperationException("FR-DATA-07.6 미구현");
  }
}
