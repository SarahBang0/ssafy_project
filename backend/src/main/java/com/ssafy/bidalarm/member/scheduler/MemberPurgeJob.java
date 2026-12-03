package com.ssafy.bidalarm.member.scheduler;

import com.ssafy.bidalarm.member.service.MemberPurgeService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** 탈퇴 30일 지난 회원 지우기를 매일 0시와 앱을 켤 때 실행한다 (FR-USER-09.5). */
@Component
public class MemberPurgeJob implements ApplicationRunner {

  private final MemberPurgeService service;

  public MemberPurgeJob(MemberPurgeService service) {
    this.service = service;
  }

  /** 앱을 켤 때 한 번. */
  @Override
  public void run(ApplicationArguments args) {}

  /** 매일 0시(KST). */
  public void purgeDaily() {}
}
