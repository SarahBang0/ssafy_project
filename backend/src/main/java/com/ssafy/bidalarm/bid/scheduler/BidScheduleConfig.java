package com.ssafy.bidalarm.bid.scheduler;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 스케줄링 설정 (FR-DATA-01.6). */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "collect.schedule.enabled", havingValue = "true")
public class BidScheduleConfig {}
