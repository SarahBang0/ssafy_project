package com.ssafy.bidalarm.bid.scheduler;

import com.ssafy.bidalarm.bid.service.CollectLogRecorder;
import java.time.Clock;
import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.AnyNestedCondition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Conditional;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** 앱 시작 때 남은 RUNNING 이력을 정리한다 (FR-DATA-05.8). */
@Component
@Order(1)
@Conditional(CollectLogCleanupRunner.AnyCollectEnabled.class)
public class CollectLogCleanupRunner implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(CollectLogCleanupRunner.class);

  private final CollectLogRecorder recorder;
  private final Clock clock;

  public CollectLogCleanupRunner(CollectLogRecorder recorder, Clock clock) {
    this.recorder = recorder;
    this.clock = clock;
  }

  @Override
  public void run(ApplicationArguments args) {
    try {
      recorder.failLeftRunning(LocalDateTime.now(clock));
    } catch (RuntimeException e) {
      log.error("남은 RUNNING 정리 실패, 앱은 계속 시작합니다: {}", e.toString());
    }
  }

  /** 수집 설정 넷 중 하나라도 켜져 있으면 참 (정기 수집, 공고·사전규격·제한 초기 적재). */
  static class AnyCollectEnabled extends AnyNestedCondition {

    AnyCollectEnabled() {
      super(ConfigurationPhase.REGISTER_BEAN);
    }

    @ConditionalOnProperty(name = "collect.schedule.enabled", havingValue = "true")
    static class Schedule {}

    @ConditionalOnProperty(name = "collect.initial-load.enabled", havingValue = "true")
    static class InitialLoad {}

    @ConditionalOnProperty(name = "collect.initial-load.prespec.enabled", havingValue = "true")
    static class InitialPreSpecLoad {}

    @ConditionalOnProperty(name = "collect.initial-load.limit.enabled", havingValue = "true")
    static class InitialLimitLoad {}
  }
}
