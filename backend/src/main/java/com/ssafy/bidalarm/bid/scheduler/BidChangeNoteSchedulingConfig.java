package com.ssafy.bidalarm.bid.scheduler;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.task.ThreadPoolTaskSchedulerBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * 변경 해설 회차 전용 예약 스레드 설정. FR-AI-06.4
 *
 * <p>TaskScheduler 빈을 직접 만들면 Boot의 기본 taskScheduler가 물러난다. 요약이 켜져 있으면 요약 설정이 기본 taskScheduler를
 * 만들므로, 요약이 꺼졌을 때만 여기서 만든다.
 */
@Configuration
@ConditionalOnProperty(name = "ai.changenote.enabled", havingValue = "true")
public class BidChangeNoteSchedulingConfig {

  @Bean
  @ConditionalOnProperty(name = "ai.summary.enabled", havingValue = "false", matchIfMissing = true)
  public ThreadPoolTaskScheduler taskScheduler(ThreadPoolTaskSchedulerBuilder builder) {
    return builder.build();
  }

  @Bean
  public ThreadPoolTaskScheduler bidChangeNoteTaskScheduler(
      ThreadPoolTaskSchedulerBuilder builder) {
    return builder.poolSize(1).threadNamePrefix("bid-change-note-").build();
  }
}
