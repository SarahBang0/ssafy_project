package com.ssafy.bidalarm.bid.config;

import com.ssafy.bidalarm.bid.service.InitialLoadRangeCalculator;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 초기 적재 구간 계산기 빈 등록 (FR-DATA-03.2). */
@Configuration
public class InitialLoadConfig {

  @Bean
  public InitialLoadRangeCalculator initialLoadRangeCalculator(Clock clock) {
    return new InitialLoadRangeCalculator(clock);
  }
}
