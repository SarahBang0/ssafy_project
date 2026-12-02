package com.ssafy.bidalarm.member.service;

import com.ssafy.bidalarm.global.auth.IssuedToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 비밀번호 변경 + 기존 Refresh 전체 삭제 + 새 Refresh 발급을 한 트랜잭션으로. FR-USER-05.4 */
@Service
public class PasswordChangeService {

  private final MemberService memberService;
  private final RefreshTokenService refreshTokenService;
  private final TransactionTemplate transactionTemplate;

  public PasswordChangeService(
      MemberService memberService,
      RefreshTokenService refreshTokenService,
      PlatformTransactionManager transactionManager) {
    this.memberService = memberService;
    this.refreshTokenService = refreshTokenService;
    this.transactionTemplate = new TransactionTemplate(transactionManager);
  }

  public IssuedToken changePassword(long memberId, String currentPassword, String newPassword) {
    return transactionTemplate.execute(
        status -> {
          memberService.changePassword(memberId, currentPassword, newPassword);
          refreshTokenService.deleteAllByMember(memberId);
          return refreshTokenService.issue(memberId);
        });
  }
}
