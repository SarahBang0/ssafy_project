package com.ssafy.bidalarm.bid.scheduler;

import com.ssafy.bidalarm.bid.service.InitialBidLoader;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** 설정을 켜면 앱 시작 때 초기 적재를 한 번 부른다 (FR-DATA-03.3). */
@Component
@ConditionalOnProperty(name = "collect.initial-load.enabled", havingValue = "true")
public class InitialLoadRunner implements ApplicationRunner {

  private final InitialBidLoader loader;

  public InitialLoadRunner(InitialBidLoader loader) {
    this.loader = loader;
  }

  @Override
  public void run(ApplicationArguments args) {}
}
