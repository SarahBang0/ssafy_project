package com.ssafy.bidalarm.prespec.scheduler;

import com.ssafy.bidalarm.prespec.service.InitialPreSpecLoader;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** 설정을 켜면 앱 시작 때 사전규격 초기 적재를 한 번 부른다 (FR-DATA-09.6). */
@Component
@ConditionalOnProperty(name = "collect.initial-load.prespec.enabled", havingValue = "true")
public class InitialPreSpecLoadRunner implements ApplicationRunner {

  public InitialPreSpecLoadRunner(InitialPreSpecLoader loader) {}

  @Override
  public void run(ApplicationArguments args) {
    throw new UnsupportedOperationException("FR-DATA-09.6 미구현");
  }
}
