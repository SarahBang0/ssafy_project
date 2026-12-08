package com.ssafy.bidalarm.bid.scheduler;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.task.ThreadPoolTaskSchedulerBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * 3줄 요약 회차 전용 예약 스레드 설정. FR-AI-02.4
 *
 * <p>TaskScheduler 빈을 직접 만들면 Boot의 기본 taskScheduler가 물러나므로, 다른 @Scheduled 작업이 쓰는 기본
 * taskScheduler(스레드 1개, Boot 설정을 따름)도 같이 만든다.
 */
@Configuration
@ConditionalOnProperty(name = "ai.summary.enabled", havingValue = "true")
public class BidSummarySchedulingConfig {

  @Bean
  public ThreadPoolTaskScheduler taskScheduler(ThreadPoolTaskSchedulerBuilder builder) {
    return builder.build();
  }

  @Bean
  public ThreadPoolTaskScheduler bidSummaryTaskScheduler(ThreadPoolTaskSchedulerBuilder builder) {
    return builder.poolSize(1).threadNamePrefix("bid-summary-").build();
  }
}
