package com.ssafy.bidalarm.member.service;

import java.time.Clock;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 탈퇴 + Refresh 전체 삭제를 한 트랜잭션으로. FR-USER-05.5 */
@Service
public class WithdrawService {

  private final MemberService memberService;
  private final RefreshTokenService refreshTokenService;
  private final TransactionTemplate transactionTemplate;

  public WithdrawService(
      MemberService memberService,
      RefreshTokenService refreshTokenService,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.memberService = memberService;
    this.refreshTokenService = refreshTokenService;
    this.transactionTemplate = new TransactionTemplate(transactionManager);
  }

  public LocalDate withdraw(long memberId, String password) {
    transactionTemplate.executeWithoutResult(
        status -> {
          memberService.withdraw(memberId, password);
          refreshTokenService.deleteAllByMember(memberId);
        });
    return null; // 빈 껍데기 (FR-USER-09.1 Green에서 구현)
  }
}
