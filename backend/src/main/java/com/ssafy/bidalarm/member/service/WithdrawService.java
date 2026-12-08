package com.ssafy.bidalarm.member.service;

import java.time.Clock;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 탈퇴 + Refresh 전체 삭제를 한 트랜잭션으로. FR-USER-05.5 */
@Service
public class WithdrawService {

  /** 탈퇴 뒤 같은 이메일로 다시 가입할 수 없는 날수. 탈퇴한 날짜(KST) 기준. D-78 */
  static final int REJOIN_WAIT_DAYS = 30;

  private final MemberService memberService;
  private final RefreshTokenService refreshTokenService;
  private final TransactionTemplate transactionTemplate;
  private final Clock clock;

  public WithdrawService(
      MemberService memberService,
      RefreshTokenService refreshTokenService,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.memberService = memberService;
    this.refreshTokenService = refreshTokenService;
    this.transactionTemplate = new TransactionTemplate(transactionManager);
    this.clock = clock;
  }

  /** 탈퇴한 날짜 + 30일(다시 가입할 수 있는 날)을 돌려준다. */
  public LocalDate withdraw(long memberId, String password) {
    return withdraw(memberId, password, null);
  }

  /** 비밀번호 없는 회원은 password 대신 email로 확인한다. FR-USER-10.5 */
  public LocalDate withdraw(long memberId, String password, String email) {
    LocalDate withdrawnOn = LocalDate.now(clock);
    transactionTemplate.executeWithoutResult(
        status -> {
          memberService.withdraw(memberId, password, email, withdrawnOn);
          refreshTokenService.deleteAllByMember(memberId);
        });
    return withdrawnOn.plusDays(REJOIN_WAIT_DAYS);
  }

  /** 지금 탈퇴하면 다시 가입할 수 있는 날(오늘 + 30일). 탈퇴한 회원이면 401. FR-USER-09.2 */
  public LocalDate rejoinableOn(long memberId) {
    memberService.getMyInfo(memberId);
    return LocalDate.now(clock).plusDays(REJOIN_WAIT_DAYS);
  }
}
