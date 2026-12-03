package com.ssafy.bidalarm.member.scheduler;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 회원 지우기 스케줄링 설정 (FR-USER-09.5). */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "member.purge.enabled", havingValue = "true")
public class MemberPurgeScheduleConfig {}
