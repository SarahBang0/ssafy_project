package com.ssafy.bidalarm.prespec.scheduler;

import com.ssafy.bidalarm.prespec.service.InitialPreSpecLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** 설정을 켜면 앱 시작 때 사전규격 초기 적재를 한 번 부른다 (FR-DATA-09.6). */
@Component
@Order(3)
@ConditionalOnProperty(name = "collect.initial-load.prespec.enabled", havingValue = "true")
public class InitialPreSpecLoadRunner implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(InitialPreSpecLoadRunner.class);

  private final InitialPreSpecLoader loader;

  public InitialPreSpecLoadRunner(InitialPreSpecLoader loader) {
    this.loader = loader;
  }

  @Override
  public void run(ApplicationArguments args) {
    try {
      loader.load();
    } catch (RuntimeException e) {
      log.error("사전규격 초기 적재 실패, 앱은 계속 시작합니다 (설정을 켠 채 재기동하면 다시 시도): {}", e.toString());
    }
  }
}
