package com.ssafy.bidalarm.member.scheduler;

import com.ssafy.bidalarm.member.service.MemberPurgeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 탈퇴 30일 지난 회원 지우기를 매일 0시와 앱을 켤 때 실행한다 (FR-USER-09.5). */
@Component
@Order(0)
@ConditionalOnProperty(name = "member.purge.enabled", havingValue = "true")
public class MemberPurgeJob implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(MemberPurgeJob.class);

  private final MemberPurgeService service;

  public MemberPurgeJob(MemberPurgeService service) {
    this.service = service;
  }

  /** 앱을 켤 때 한 번. */
  @Override
  public void run(ApplicationArguments args) {
    purge();
  }

  /** 매일 0시(KST). */
  @Scheduled(cron = "0 0 0 * * *", zone = "Asia/Seoul")
  public void purgeDaily() {
    purge();
  }

  private void purge() {
    try {
      int purged = service.purge();
      log.info("탈퇴 회원 지우기 완료: {}명", purged);
    } catch (RuntimeException e) {
      // 예외 메시지·스택은 DB 오류 글에 이메일이 섞일 수 있어 클래스 이름만 남긴다.
      log.error("탈퇴 회원 지우기 실패: {}", e.getClass().getSimpleName());
    }
  }
}
